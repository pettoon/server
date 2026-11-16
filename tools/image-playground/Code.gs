/**
 * PETTOON 디자이너용 이미지 생성 테스트 페이지 (Google Apps Script 웹앱)
 *
 * 스크립트 속성 (프로젝트 설정 → 스크립트 속성)
 *   GEMINI_API_KEY : Gemini API 키 (필수)
 *   ACCESS_CODE    : 디자이너에게 전달할 접근 코드 (필수)
 *   DAILY_LIMIT    : 하루 최대 생성 장 수 (선택, 기본 50)
 */

// 모델 이름은 버전마다 바뀝니다. listModels() 실행 결과나 Google 공식 문서로 확인한 뒤 수정하세요.
// type: 'gemini' → generateContent 호출, 'imagen' → predict 호출
const MODELS = [
  // pricing (USD): inputPerM = 입력 100만 토큰당, imageOut = 생성 이미지 1장당.
  // AI Studio 모델 목록의 가격 기준이며 바뀔 수 있으니 공식 가격표를 보고 갱신하세요.
  { id: 'gemini-nano-banana-2.1', label: 'Nano Banana 2.1', type: 'gemini', pricing: { inputPerM: 1.50, imageOut: 0.0336 } },
  { id: 'gemini-3.1-flash-lite-image', label: 'Nano Banana 2 Lite', type: 'gemini', pricing: { inputPerM: 0.25, imageOut: 0.0336 } },
  { id: 'gemini-3.1-flash-image', label: 'Nano Banana 2', type: 'gemini', pricing: { inputPerM: 0.50, imageOut: 0.0672 } },
  { id: 'gemini-3-pro-image', label: 'Nano Banana Pro', type: 'gemini', pricing: { inputPerM: 2.00, imageOut: 0.134 } },
  { id: 'gemini-2.5-flash-image', label: 'Nano Banana', type: 'gemini', pricing: { inputPerM: 0.30, imageOut: 0.039 } },
  // Imagen 계열은 AI Studio 모델 목록에서 확인되지 않아 뺐습니다. 쓰려면 아래 줄의 id를 확인해서 주석을 풉니다.
  // { id: 'imagen-4.0-generate-001', label: 'Imagen 4', type: 'imagen' },
];

const ASPECT_RATIOS = ['1:1', '3:4', '4:3', '9:16', '16:9'];
const API_BASE = 'https://generativelanguage.googleapis.com/v1beta/models/';
const MAX_PROMPT_LENGTH = 2000;
const MAX_COUNT = 4;
const MAX_ATTACHMENTS = 4;
const MAX_ATTACHMENT_BASE64 = 7 * 1024 * 1024; // 첨부 이미지 한 장당 base64 길이 상한
const ALLOWED_MIME = ['image/png', 'image/jpeg', 'image/webp'];
const DEFAULT_DAILY_LIMIT = 40;
const TIME_ZONE = 'Asia/Seoul';
// 스크립트 속성 USD_KRW_RATE가 없을 때 쓰는 가정 환율입니다. 실제 환율로 속성을 설정하세요.
const DEFAULT_USD_KRW = 1400;

function doGet() {
  return HtmlService.createHtmlOutputFromFile('Index')
    .setTitle('PETTOON 이미지 생성 테스트')
    .addMetaTag('viewport', 'width=device-width, initial-scale=1');
}

/** 페이지가 처음 열릴 때 모델 목록과 비율 목록을 내려줍니다. */
function getConfig() {
  return {
    models: MODELS.map(m => ({ id: m.id, label: m.label, type: m.type })),
    aspectRatios: ASPECT_RATIOS,
  };
}

/** 페이지에서 호출하는 이미지 생성 함수입니다. */
function generateImage(request) {
  const props = PropertiesService.getScriptProperties();
  const apiKey = props.getProperty('GEMINI_API_KEY');
  const accessCode = props.getProperty('ACCESS_CODE');
  if (!apiKey || !accessCode) {
    throw new Error('서버 설정이 끝나지 않았습니다. 관리자에게 문의하세요.');
  }

  const req = request || {};
  if (String(req.accessCode || '') !== accessCode) {
    Utilities.sleep(1000); // 접근 코드 무작위 대입을 늦춥니다.
    throw new Error('접근 코드가 올바르지 않습니다.');
  }

  const model = MODELS.find(m => m.id === req.model);
  if (!model) throw new Error('지원하지 않는 모델입니다.');

  const prompt = String(req.prompt || '').trim();
  if (!prompt) throw new Error('프롬프트를 입력하세요.');
  if (prompt.length > MAX_PROMPT_LENGTH) {
    throw new Error(`프롬프트는 ${MAX_PROMPT_LENGTH}자 이하로 입력하세요.`);
  }

  const aspectRatio = ASPECT_RATIOS.includes(req.aspectRatio) ? req.aspectRatio : '1:1';
  const count = Math.min(Math.max(parseInt(req.count, 10) || 1, 1), MAX_COUNT);

  const attachments = normalizeAttachments_(req.images);
  if (attachments.length && model.type !== 'gemini') {
    throw new Error('첨부 이미지는 Nano Banana(Gemini) 계열 모델에서만 사용할 수 있습니다.');
  }

  const usage = reserveQuota_(props, count);
  try {
    const result = model.type === 'imagen'
      ? callImagen_(apiKey, model.id, prompt, aspectRatio, count)
      : callGemini_(apiKey, model.id, prompt, aspectRatio, count, attachments);

    // 일부만 성공했으면 실패한 장 수는 한도에서 되돌립니다.
    let usedToday = usage.used;
    if (result.failed) {
      releaseQuota_(props, result.failed);
      usedToday -= result.failed;
    }
    return Object.assign(result, {
      model: model.label,
      usedToday: usedToday,
      dailyLimit: usage.limit,
      cost: estimateCost_(props, model, result.images.length, result.inputTokens || 0),
    });
  } catch (e) {
    releaseQuota_(props, count); // 실패한 생성은 한도에서 빼지 않습니다.
    throw e;
  }
}

/**
 * Gemini 이미지 모델은 한 번 호출에 한 장씩 만들어서, 장 수만큼 동시에 호출합니다.
 * 일부만 실패하면 성공한 이미지만 돌려주고 failed에 실패 장 수를 담습니다.
 */
function callGemini_(apiKey, model, prompt, aspectRatio, count, attachments) {
  // 첨부 이미지를 먼저, 프롬프트 텍스트를 마지막에 보냅니다.
  const parts = (attachments || [])
    .map(a => ({ inlineData: { mimeType: a.mimeType, data: a.data } }))
    .concat([{ text: prompt }]);
  const body = {
    contents: [{ parts: parts }],
    generationConfig: {
      responseModalities: ['TEXT', 'IMAGE'],
      imageConfig: { aspectRatio: aspectRatio },
    },
  };
  const requests = [];
  for (let i = 0; i < count; i++) {
    requests.push(Object.assign({ url: API_BASE + model + ':generateContent' }, buildRequest_(apiKey, body)));
  }

  const images = [];
  const texts = [];
  let failed = 0;
  let lastError = '';
  let inputTokens = 0;

  UrlFetchApp.fetchAll(requests).forEach(res => {
    try {
      const json = parseResponse_(res);
      inputTokens += (json.usageMetadata || {}).promptTokenCount || 0;
      const candidate = (json.candidates || [])[0] || {};
      const parts = (candidate.content || {}).parts || [];
      const found = parts
        .filter(p => p.inlineData && p.inlineData.data)
        .map(p => ({ mimeType: p.inlineData.mimeType || 'image/png', data: p.inlineData.data }));
      const text = parts.filter(p => p.text).map(p => p.text).join('\n');

      if (!found.length) {
        const reason = candidate.finishReason || (json.promptFeedback || {}).blockReason;
        throw new Error('이미지가 생성되지 않았습니다.'
          + (reason ? ` (사유: ${reason})` : '')
          + (text ? ` 응답: ${text}` : ''));
      }
      found.forEach(img => images.push(img));
      if (text) texts.push(text);
    } catch (e) {
      failed += 1;
      lastError = e.message;
    }
  });

  if (!images.length) throw new Error(lastError || '이미지가 생성되지 않았습니다.');
  return { images: images, text: texts.join('\n'), failed: failed, inputTokens: inputTokens };
}

/**
 * 이번 생성의 예상 비용을 계산합니다. (생성 이미지 단가 + 입력 토큰 비용)
 * 텍스트 응답·추론 토큰 비용은 빠져 있어서 실제 청구액과 조금 다를 수 있습니다.
 */
function estimateCost_(props, model, imageCount, inputTokens) {
  if (!model.pricing) return null;
  const configured = parseFloat(props.getProperty('USD_KRW_RATE'));
  const hasRate = isFinite(configured) && configured > 0;
  const rate = hasRate ? configured : DEFAULT_USD_KRW;
  const usd = imageCount * model.pricing.imageOut + (inputTokens / 1000000) * model.pricing.inputPerM;
  return {
    usd: usd,
    krw: usd * rate,
    rate: rate,
    rateIsDefault: !hasRate,
    imageCount: imageCount,
    inputTokens: inputTokens,
  };
}

/** 페이지에서 받은 첨부 이미지를 검사해서 {mimeType, data} 목록으로 돌려줍니다. */
function normalizeAttachments_(images) {
  if (!images) return [];
  if (!Array.isArray(images)) throw new Error('첨부 이미지 형식이 올바르지 않습니다.');
  if (images.length > MAX_ATTACHMENTS) {
    throw new Error(`첨부 이미지는 최대 ${MAX_ATTACHMENTS}장까지 가능합니다.`);
  }
  return images.map(img => {
    const mimeType = String((img && img.mimeType) || '');
    const data = String((img && img.data) || '');
    if (ALLOWED_MIME.indexOf(mimeType) === -1) {
      throw new Error('첨부 이미지는 PNG, JPEG, WebP만 사용할 수 있습니다.');
    }
    if (!data || data.length > MAX_ATTACHMENT_BASE64 || !/^[A-Za-z0-9+\/=]+$/.test(data)) {
      throw new Error('첨부 이미지가 비었거나 너무 큽니다. 더 작은 이미지를 사용하세요.');
    }
    return { mimeType: mimeType, data: data };
  });
}

function callImagen_(apiKey, model, prompt, aspectRatio, count) {
  const body = {
    instances: [{ prompt: prompt }],
    parameters: { sampleCount: count, aspectRatio: aspectRatio },
  };
  const json = post_(apiKey, model + ':predict', body);
  const images = (json.predictions || [])
    .filter(p => p.bytesBase64Encoded)
    .map(p => ({ mimeType: p.mimeType || 'image/png', data: p.bytesBase64Encoded }));

  if (!images.length) {
    throw new Error('이미지가 생성되지 않았습니다. 프롬프트가 안전 정책에 걸렸을 수 있습니다.');
  }
  return { images: images, text: '' };
}

function post_(apiKey, path, body) {
  return parseResponse_(UrlFetchApp.fetch(API_BASE + path, buildRequest_(apiKey, body)));
}

function buildRequest_(apiKey, body) {
  return {
    method: 'post',
    contentType: 'application/json',
    headers: { 'x-goog-api-key': apiKey },
    payload: JSON.stringify(body),
    muteHttpExceptions: true,
  };
}

function parseResponse_(res) {
  const code = res.getResponseCode();
  const text = res.getContentText();
  let json = {};
  try {
    json = JSON.parse(text);
  } catch (e) {
    // JSON이 아닌 응답은 아래에서 원문 일부로 보여줍니다.
  }
  if (code >= 400) {
    const message = (json.error && json.error.message) || text.slice(0, 300);
    throw new Error(`API 오류 (${code}): ${message}`);
  }
  return json;
}

/** 하루 생성 한도를 확인하고, 이번 요청 장 수만큼 미리 차감합니다. */
function reserveQuota_(props, count) {
  const limit = parseInt(props.getProperty('DAILY_LIMIT'), 10) || DEFAULT_DAILY_LIMIT;
  const key = usageKey_();
  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    props.getKeys()
      .filter(k => k.indexOf('USAGE_') === 0 && k !== key)
      .forEach(k => props.deleteProperty(k));

    const used = parseInt(props.getProperty(key), 10) || 0;
    if (used + count > limit) {
      throw new Error(`오늘 생성 한도(${limit}장)를 넘었습니다. 남은 장 수: ${Math.max(limit - used, 0)}장`);
    }
    props.setProperty(key, String(used + count));
    return { used: used + count, limit: limit };
  } finally {
    lock.releaseLock();
  }
}

function releaseQuota_(props, count) {
  const key = usageKey_();
  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    const used = parseInt(props.getProperty(key), 10) || 0;
    props.setProperty(key, String(Math.max(used - count, 0)));
  } finally {
    lock.releaseLock();
  }
}

function usageKey_() {
  return 'USAGE_' + Utilities.formatDate(new Date(), TIME_ZONE, 'yyyyMMdd');
}

/**
 * 편집기에서 직접 실행하는 확인용 함수입니다.
 * API 키로 쓸 수 있는 이미지 관련 모델 이름을 실행 로그에 출력합니다.
 */
function listModels() {
  const apiKey = PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY');
  if (!apiKey) throw new Error('스크립트 속성에 GEMINI_API_KEY를 먼저 넣으세요.');

  let pageToken = '';
  do {
    const url = API_BASE.replace(/\/$/, '') + '?pageSize=100'
      + (pageToken ? '&pageToken=' + encodeURIComponent(pageToken) : '');
    const res = UrlFetchApp.fetch(url, {
      headers: { 'x-goog-api-key': apiKey },
      muteHttpExceptions: true,
    });
    const json = JSON.parse(res.getContentText());
    if (json.error) throw new Error(json.error.message);

    (json.models || [])
      .filter(m => /image|imagen/i.test(m.name))
      .forEach(m => Logger.log(
        `${m.name.replace('models/', '')}  [${(m.supportedGenerationMethods || []).join(', ')}]`));
    pageToken = json.nextPageToken || '';
  } while (pageToken);
}
