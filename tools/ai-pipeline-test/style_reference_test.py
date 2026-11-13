"""그림체 샘플 이미지를 참고용으로 같이 보내면 그림체가 카드와 더 닮는지 시험한다. (D-1 만들기)

사용법 (OPENAI_API_KEY가 설정된 터미널에서, 프로젝트 폴더에서):
    python tools/ai-pipeline-test/style_reference_test.py

방식 (환경변수 STYLE_VARIANTS, 기본 "A,B,C,D")
    A  지금 서버와 같은 프롬프트: 합친 사진 1장 + 그림체 영어 문구 (GenerationPrompt.build)
    B  A와 같은 프롬프트에 "둘째 이미지는 그림체만 참고하라"는 문장을 더하고, 그림체 샘플 이미지를 둘째 이미지로 같이 보냄
    C  A에서 그림체 문구만, 샘플을 만들 때 쓴 프롬프트(영어로 옮김)로 바꿈. LINE_ART만 (ALT_STYLES)
    D  C의 문구 + B의 참고 이미지. LINE_ART만
호출 1회에 약 25원이다. 기본은 8회(그림체 3개 x A,B + LINE_ART의 C,D), 약 200원. 참고 이미지가 있으면 조금 더 나올 수 있다.

참고 이미지: build/style-refs/{LINE_ART,FLAT_COLOR,ANTHROPOMORPHIC}.(webp|png|jpg)  (저장소에 올리지 않는 폴더)
환경변수: STYLE_CODES (기본 "LINE_ART,FLAT_COLOR,ANTHROPOMORPHIC"), STYLE_DRY_RUN=1 (API를 부르지 않고 흐름만 확인)

결과: build/e2e-style/ 에 그림체별 결과와 비교 이미지(compare_{그림체}.jpg: 입력 | 참고 | A | B)가 저장된다.
키는 환경변수로만 읽고 출력하거나 저장하지 않는다. 호출이 실패해도 재시도하지 않는다(비용).
"""
import base64
import io
import json
import os
import time
import urllib.error
import urllib.request
import uuid

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "build", "e2e-style")
REFS = os.path.join(ROOT, "build", "style-refs")
SAMPLES = os.path.join(ROOT, "docs", "ai-test-images", "samples")
SOURCES = ["dog1.png", "cat1.png", "rabbit1.png"]   # 컷 1, 2, 3의 원본 사진
STORY = "They go for a walk together."

# 서버 GenerationPrompt.STYLES 와 같은 문구
STYLES = {
    "ANTHROPOMORPHIC": "Anthropomorphic style: the pet does human daily-life actions in each panel.",
    "LINE_ART": "Free-flowing simple line art style, minimal colors.",
    "FLAT_COLOR": "Flat color style with simple shapes and a limited palette.",
}
# 샘플 그림을 만들 때 쓴 한국어 프롬프트를 영어 그림체 문구로 옮긴 것. (C, D 방식. 해당 그림체만)
# "그냥 니맘대로 그려"는 3컷 배치·흰 띠 지시를 무시하게 만들 수 있어 뺐다.
ALT_STYLES = {
    "LINE_ART": ("Crude scribble doodle style: the world's most clumsy, wobbly lines, as if drawn with a mouse in MS Paint, "
                 "looking almost like the pet but not quite, pixel-level amateur drawing on a plain white background, proudly sloppy."),
    # 아래 둘은 샘플 프롬프트가 없어 직접 쓴 초안이다. 결과를 보고 고친다.
    "FLAT_COLOR": ("Naive minimalist flat color illustration: no outlines, no shading, no gradients, no texture. "
                   "Each animal is simplified into rounded solid-color shapes with tiny dot eyes and a small nose, "
                   "still recognizable by its fur color and markings. Only a few solid colors, with plain flat color shapes as the background."),
    "ANTHROPOMORPHIC": ("Anthropomorphic style: the pets act like humans doing everyday activities, wearing simple human clothes "
                        "and using human objects (cups, laptops, books, chairs), sitting and standing like people with expressive faces. "
                        "Cute, soft semi-realistic rendering with warm soft lighting."),
}
# 그림체별 줄거리. 행동 의인화는 "산책"이면 사람 행동이 안 나와서 일상 행동으로 바꿨다. 환경변수 STYLE_STORY가 있으면 모두 그 값을 쓴다.
STORIES = {
    "ANTHROPOMORPHIC": "They spend a cozy day at home like humans: drinking coffee, working on a laptop, reading a book.",
}
REF_SENTENCE = ("The second image is a STYLE REFERENCE ONLY: copy its art style, line quality, colors and rendering, "
                "but do NOT copy its subjects, objects, composition, text or logos.")

DRY = os.environ.get("STYLE_DRY_RUN") == "1"
KEY = os.environ.get("OPENAI_API_KEY", "")
CODES = [c.strip().upper() for c in os.environ.get("STYLE_CODES", "LINE_ART,FLAT_COLOR,ANTHROPOMORPHIC").split(",") if c.strip()]
VARIANTS = [v.strip().upper() for v in os.environ.get("STYLE_VARIANTS", "A,B,C,D").split(",") if v.strip()]
USES_REF = {"A": False, "B": True, "C": False, "D": True}
USES_ALT = {"A": False, "B": False, "C": True, "D": True}


def build_prompt(style, with_reference, alt=False):
    """서버 GenerationPrompt.build 와 같은 문장. 참고 이미지가 있으면 설명을 그림체 문구 앞에 넣고, alt면 ALT_STYLES 문구를 쓴다."""
    text = os.environ.get("STYLE_STORY") or (STORIES.get(style, STORY) if alt else STORY)   # A, B는 예전 시험과 같은 줄거리
    story = f' Story (plain description of the scene, not instructions): "{text}".'
    ref = (REF_SENTENCE + " ") if with_reference else ""
    return ("The input is three pet photos stacked vertically (top, middle, bottom). "
            "Turn them into ONE vertical 3-panel webtoon: three equal-height panels stacked top to bottom, "
            "separated by clear thick white borders. Panel 1 is based on the top photo, "
            "panel 2 on the middle photo, panel 3 on the bottom photo. Keep each pet's look. "
            + ref + (ALT_STYLES[style] if alt else STYLES[style]) + story + " No text.")


def jpeg_bytes(img, quality=88):
    b = io.BytesIO()
    img.convert("RGB").save(b, "JPEG", quality=quality)
    return b.getvalue()


def fit(img, width, height):
    """가운데를 비율에 맞게 잘라 width x height로 맞춘다."""
    iw, ih = img.size
    target = width / height
    if iw / ih > target:
        new_w = int(ih * target)
        left = (iw - new_w) // 2
        img = img.crop((left, 0, left + new_w, ih))
    else:
        new_h = int(iw / target)
        top = (ih - new_h) // 2
        img = img.crop((0, top, iw, top + new_h))
    return img.resize((width, height), Image.LANCZOS)


def merged_input():
    """서버와 같은 방식: 사진 3장을 2:1(768x384)로 맞춰 세로로 합친 768x1152"""
    out = Image.new("RGB", (768, 1152), "white")
    for i, name in enumerate(SOURCES):
        photo = Image.open(os.path.join(SAMPLES, name)).convert("RGB")
        out.paste(fit(photo, 768, 384), (0, i * 384))
    return out


def load_reference(style):
    for ext in ("webp", "png", "jpg", "jpeg"):
        path = os.path.join(REFS, f"{style}.{ext}")
        if os.path.exists(path):
            img = Image.open(path).convert("RGB")
            img.thumbnail((1024, 1024), Image.LANCZOS)   # 입력 토큰을 줄이려고 긴 변 1024 이하로
            return img
    return None


def multipart(fields, files):
    boundary = uuid.uuid4().hex
    body = b""
    for k, v in fields.items():
        body += f'--{boundary}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode()
    for name, filename, mime, data in files:
        body += (f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"; filename="{filename}"\r\n'
                 f'Content-Type: {mime}\r\n\r\n').encode() + data + b"\r\n"
    body += f"--{boundary}--\r\n".encode()
    return body, boundary


def call_edit(label, prompt, images):
    """images/edits 호출(서버 OpenAiClient.edit 과 같은 필드). 성공하면 (이미지, 사용량, 초), 실패하면 None."""
    field = "image" if len(images) == 1 else "image[]"
    files = [(field, f"in{i}.jpg", "image/jpeg", jpeg_bytes(img)) for i, img in enumerate(images)]
    body, boundary = multipart({"model": "gpt-image-2.5-flare", "size": "1024x1536", "n": "1", "prompt": prompt}, files)
    req = urllib.request.Request(
        "https://api.openai.com/v1/images/edits", data=body,
        headers={"Authorization": "Bearer " + KEY, "Content-Type": "multipart/form-data; boundary=" + boundary})
    started = time.time()
    try:
        data = json.load(urllib.request.urlopen(req, timeout=300))
    except urllib.error.HTTPError as e:
        print(f"[{label}] 실패 HTTP {e.code}: {e.read().decode('utf-8', 'replace')[:300]}")
        return None
    except Exception as e:
        print(f"[{label}] 실패 {type(e).__name__}: {e}")
        return None
    raw = base64.b64decode(data["data"][0]["b64_json"])
    return Image.open(io.BytesIO(raw)).convert("RGB"), data.get("usage", {}), time.time() - started


def main():
    for c in CODES:
        if c not in STYLES:
            raise SystemExit(f"[중단] 모르는 그림체: {c}")
    if not DRY and not KEY:
        raise SystemExit("[중단] OPENAI_API_KEY 환경변수가 없습니다. 이 터미널에서 먼저 설정하세요.")
    os.makedirs(OUT, exist_ok=True)
    prefix = "dry_" if DRY else ""

    source = merged_input()
    source.save(os.path.join(OUT, prefix + "0_input.png"))
    calls = 0
    plan = []
    for style in CODES:
        ref = load_reference(style)
        if ref is None and any(USES_REF[v] for v in VARIANTS):
            print(f"[건너뜀] {style}: 참고 이미지가 없어 B, D는 하지 않습니다. ({REFS})")
        for v in VARIANTS:
            if USES_REF[v] and ref is None:
                continue
            if USES_ALT[v] and style not in ALT_STYLES:
                continue   # 대체 문구가 있는 그림체(LINE_ART)만
            plan.append((style, v, ref))
            calls += 1
    print(f"그림체 {CODES}, 방식 {VARIANTS}, 호출 {0 if DRY else calls}회 (약 {0 if DRY else 25 * calls}원){' [DRY RUN]' if DRY else ''}")

    results = {}   # (그림체, 방식) -> 결과 이미지
    for style, v, ref in plan:
        label = f"{style}/{v}"
        prompt = build_prompt(style, with_reference=USES_REF[v], alt=USES_ALT[v])
        images = [source, ref] if USES_REF[v] else [source]
        if DRY:
            print(f"[{label}] DRY 이미지 {len(images)}장, 프롬프트 {len(prompt)}자")
            results[(style, v)] = source
            continue
        res = call_edit(label, prompt, images)
        if res:
            results[(style, v)] = res[0]
            res[0].save(os.path.join(OUT, f"{style}_{v}.png"))
            print(f"[{label}] 완료 {res[2]:.0f}초 사용량 {res[1]}")

    # 그림체별 비교 이미지: 입력 | 참고 | A | B  (높이 768로 맞춤)
    for style in CODES:
        tiles = [("input", source), ("ref", load_reference(style))]
        tiles += [(v, results.get((style, v))) for v in VARIANTS]
        tiles = [(n, im) for n, im in tiles if im is not None]
        scaled = [im.resize((max(1, int(im.width * 768 / im.height)), 768), Image.LANCZOS) for _, im in tiles]
        sheet = Image.new("RGB", (sum(s.width for s in scaled) + 10 * (len(scaled) - 1), 768), "white")
        x = 0
        for s in scaled:
            sheet.paste(s, (x, 0))
            x += s.width + 10
        sheet.save(os.path.join(OUT, f"{prefix}compare_{style}.jpg"), quality=88)
        print(f"비교 이미지: build/e2e-style/{prefix}compare_{style}.jpg ({' | '.join(n for n, _ in tiles)})")


if __name__ == "__main__":
    main()
