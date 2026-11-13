#!/usr/bin/env bash
# 실제 OpenAI로 D-1(만화 생성)을 끝까지 시험한다.
#
# 사용법 (OPENAI_API_KEY가 설정된 터미널에서, 프로젝트 어디서나):
#   bash tools/ai-pipeline-test/e2e_generation.sh [사진1 사진2 사진3]
# 사진을 생략하면 docs/ai-test-images/samples 의 합성 사진(강아지·고양이·토끼)을 쓴다.
# 환경변수: E2E_USER_ID(기본 2, 시드 사용자), E2E_STYLE(기본 LINE_ART), E2E_PROMPT(기본 "산책 가고 싶어요")
#
# 비용과 흔적
#  - 동물 판별 1회 + 이미지 생성 1회(약 25원). 판별에서 거부(422)되면 이미지 생성 비용은 없다.
#  - 사용자의 오늘·이번 달 한도가 1회 줄고, 개발 DB(application-local.yaml)에 생성 건 1행이 남는다.
#  - 사진과 결과는 로컬 폴더 build/storage 에 저장된다. S3는 쓰지 않는다.
#  - 키는 환경변수로만 받는다. 이 스크립트는 키를 출력하거나 파일에 저장하지 않는다.
set -u
# PowerShell에서 bash.exe를 직접 부르면 PATH에 Git의 도구(dirname, grep, cp 등)가 없다. 먼저 넣어 준다.
export PATH="/usr/bin:/mingw64/bin:$PATH"
cd "$(dirname "$0")/../.."

PORT=18080
USER_ID="${E2E_USER_ID:-2}"
STYLE="${E2E_STYLE:-LINE_ART}"
OUT_DIR="build/e2e-generation"
LOG="$OUT_DIR/app.log"
mkdir -p "$OUT_DIR"

if [ -z "${OPENAI_API_KEY:-}" ]; then
  echo "[중단] OPENAI_API_KEY 환경변수가 없습니다. 이 터미널에서 먼저 설정하세요. (예: \$env:OPENAI_API_KEY = '...')"
  exit 1
fi
if netstat -ano | grep -qE ":$PORT\s.*LISTENING"; then
  echo "[중단] 포트 $PORT 를 이미 쓰고 있습니다."
  exit 1
fi

if [ "$#" -ge 3 ]; then PHOTOS=("$1" "$2" "$3"); else
  PHOTOS=(docs/ai-test-images/samples/dog1.png docs/ai-test-images/samples/cat1.png docs/ai-test-images/samples/rabbit1.png)
fi

echo "[1/6] 사진 3장을 로컬 저장소에 준비합니다."
KEYS=()
for photo in "${PHOTOS[@]}"; do
  ext="${photo##*.}"; ext="$(echo "$ext" | tr 'A-Z' 'a-z')"; [ "$ext" = "jpeg" ] && ext="jpg"
  key="dev/webtoon-source/$USER_ID/$(python -c 'import uuid; print(uuid.uuid4())').$ext"
  mkdir -p "build/storage/$(dirname "$key")"
  cp "$photo" "build/storage/$key" || { echo "[중단] 사진을 복사하지 못했습니다: $photo"; exit 1; }
  KEYS+=("$key")
done

echo "[2/6] 임시 로그인 토큰을 만들고 서버를 시작합니다. (포트 $PORT)"
SECRET="$(python -c 'import secrets; print(secrets.token_hex(16))')"
TOKEN="$(JWT_SECRET="$SECRET" E2E_USER_ID="$USER_ID" python - <<'PY'
import os, hmac, hashlib, base64, json, time
b = lambda x: base64.urlsafe_b64encode(x).rstrip(b"=").decode()
now = int(time.time())
head = b(json.dumps({"alg": "HS256", "typ": "JWT"}, separators=(",", ":")).encode())
body = b(json.dumps({"sub": os.environ["E2E_USER_ID"], "tokenType": "access", "iat": now, "exp": now + 900},
                    separators=(",", ":")).encode())
sig = hmac.new(os.environ["JWT_SECRET"].encode(), f"{head}.{body}".encode(), hashlib.sha256).digest()
print(f"{head}.{body}.{b(sig)}")
PY
)"

JWT_SECRET="$SECRET" SERVER_PORT=$PORT ./gradlew bootRun > "$LOG" 2>&1 &
GRADLE_PID=$!

stop_server() {
  PID="$(netstat -ano | grep -E ":$PORT\s.*LISTENING" | awk '{print $5}' | head -1)"
  [ -n "${PID:-}" ] && taskkill //PID "$PID" //F //T > /dev/null 2>&1
  sleep 3
  kill $GRADLE_PID 2>/dev/null
  if netstat -ano | grep -qE ":$PORT\s.*LISTENING"; then echo "[주의] 서버가 아직 떠 있습니다. 포트 $PORT 를 직접 종료하세요."; else echo "서버를 종료했습니다."; fi
}

for i in $(seq 1 90); do
  grep -q "Started PettoonBackendApplication" "$LOG" 2>/dev/null && break
  sleep 2
done
if ! grep -q "Started PettoonBackendApplication" "$LOG" 2>/dev/null; then
  echo "[중단] 서버가 시작되지 않았습니다. 로그 끝부분:"; tail -n 15 "$LOG"; stop_server; exit 1
fi

echo "[3/6] 만화 생성을 요청합니다."
BODY="$OUT_DIR/request.json"
E2E_BODY="$BODY" E2E_STYLE="$STYLE" E2E_KEYS="$(IFS=,; echo "${KEYS[*]}")" python - <<'PY'
import os, json
prompt = os.environ.get("E2E_PROMPT") or "산책 가고 싶어요"
body = {"prompt": prompt, "style": os.environ["E2E_STYLE"], "sourceImageKeys": os.environ["E2E_KEYS"].split(",")}
open(os.environ["E2E_BODY"], "w", encoding="utf-8").write(json.dumps(body, ensure_ascii=False))
PY
RESPONSE="$OUT_DIR/response.json"
HTTP="$(curl -s -m 120 -o "$RESPONSE" -w "%{http_code}" -X POST "http://localhost:$PORT/api/webtoon-generations" \
  -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" --data-binary "@$BODY")"
echo "응답 HTTP $HTTP: $(cat "$RESPONSE")"
if [ "$HTTP" != "200" ]; then
  echo "[끝] 생성이 시작되지 않았습니다. (위 응답의 code로 원인을 확인하세요)"; stop_server; exit 1
fi
ID="$(python -c 'import json,sys; print(json.load(open(sys.argv[1], encoding="utf-8"))["data"]["generationId"])' "$RESPONSE")"

echo "[4/6] 생성 건 $ID 의 상태를 개발 DB에서 읽어 기다립니다. (최대 약 3분)"
STATUS=""
for i in $(seq 1 36); do
  ROW="$(bash scripts/db-query.sh "SELECT status FROM webtoon_generations WHERE id = $ID" 1 2>/dev/null)"
  case "$ROW" in
    *SUCCEEDED*) STATUS="SUCCEEDED"; break ;;
    *FAILED*)    STATUS="FAILED"; break ;;
    *CANCELED*)  STATUS="CANCELED"; break ;;
  esac
  sleep 5
done
echo "최종 상태: ${STATUS:-(시간 초과, 아직 처리 중)}"

echo "[5/6] 결과를 확인합니다."
bash scripts/db-query.sh "SELECT id, status, error_message, result_image_url, result_cut_image_urls, record_date, ai_requested_at FROM webtoon_generations WHERE id = $ID" 1 2>&1 | tail -n 4
RESULT_DIR="build/storage/dev/webtoon-result/$USER_ID/$ID"
if [ -d "$RESULT_DIR" ]; then
  echo "결과 파일 ($RESULT_DIR):"; ls -l "$RESULT_DIR" | awk '{print "  " $9 "  " $5 " bytes"}'
fi
echo "서버 로그에서 컷 자르기 방식:"; grep -E "컷으로 잘랐습니다|이미지 생성 실패|생성 처리 중 오류" "$LOG" | tail -n 3

echo "[6/6] 서버를 종료합니다."
stop_server
echo "완료. 응답과 요청은 $OUT_DIR 에 있습니다. 개발 DB에 생성 건 $ID 가 남아 있습니다."
