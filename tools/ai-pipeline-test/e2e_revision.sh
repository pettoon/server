#!/usr/bin/env bash
# 실제 OpenAI로 E-1(컷 수정)을 서버째 끝까지 시험한다. 부모 생성 건은 이미 완성된 건(기본 6)을 쓴다.
#
# 사용법 (OPENAI_API_KEY가 설정된 터미널에서):
#   & "C:\Program Files\Git\usr\bin\bash.exe" tools/ai-pipeline-test/e2e_revision.sh [부모 생성 건 ID]
# 환경변수: E2E_USER_ID(기본 2), E2E_REVISION_TYPE(SOURCE_IMAGE 또는 COMPLETED_RESULT, 기본 SOURCE_IMAGE),
#          E2E_CUT(기본 2), E2E_REVISION_PROMPT(기본 "창밖을 보고 있어요")
#
# 비용과 흔적
#  - 이미지 수정 호출 1회(약 25원). 동물 판별은 없다.
#  - 개발 DB(application-local.yaml)에 수정 건(REVISION) 1행이 남고, 그 부모는 더 수정할 수 없게 된다.
#    시험이 끝나면 Claude가 이 수정 건 행을 지우도록 알려 주세요.
#  - 오늘 한도가 이미 찼을 수 있어서, 이 시험의 서버에만 하루 한도를 10으로 올린다. (DB·실제 설정은 그대로)
#  - 사진과 결과는 로컬 폴더 build/storage 에 있다. S3는 쓰지 않는다.
#  - 키는 환경변수로만 받는다. 이 스크립트는 키를 출력하거나 파일에 저장하지 않는다.
set -u
export PATH="/usr/bin:/mingw64/bin:$PATH"
cd "$(dirname "$0")/../.."

PORT=18080
USER_ID="${E2E_USER_ID:-2}"
PARENT="${1:-6}"
TYPE="${E2E_REVISION_TYPE:-SOURCE_IMAGE}"
CUT="${E2E_CUT:-2}"
OUT_DIR="build/e2e-revision/server_run"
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

echo "[1/6] 부모 생성 건 $PARENT 를 확인합니다."
ROW="$(bash scripts/db-query.sh "SELECT status, kind FROM webtoon_generations WHERE id = $PARENT AND user_id = $USER_ID" 1 2>/dev/null)"
case "$ROW" in
  *SUCCEEDED*CREATE*) ;;
  *) echo "[중단] 사용자 $USER_ID 의 완성된 생성 건(CREATE, SUCCEEDED)이 아닙니다: $PARENT"; exit 1 ;;
esac
REVISED="$(bash scripts/db-query.sh "SELECT count(*) FROM webtoon_generations WHERE parent_id = $PARENT" 1 2>/dev/null | tail -n 2 | head -n 1 | tr -d ' ')"
if [ "$REVISED" != "0" ]; then
  echo "[중단] 이 생성 건은 이미 수정 건이 있습니다(수정은 생성 건당 1회). 수정 건을 지운 뒤 다시 하세요."
  exit 1
fi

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

JWT_SECRET="$SECRET" SERVER_PORT=$PORT PETTOON_GENERATION_DAILY_LIMIT=10 ./gradlew bootRun > "$LOG" 2>&1 &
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

echo "[3/6] 컷 수정을 요청합니다. (유형 $TYPE, 컷 $CUT)"
BODY="$OUT_DIR/request.json"
E2E_BODY="$BODY" E2E_TYPE="$TYPE" E2E_CUT="$CUT" python - <<'PY'
import os, json
prompt = os.environ.get("E2E_REVISION_PROMPT") or "창밖을 보고 있어요"
body = {"revisionType": os.environ["E2E_TYPE"], "cutIndex": int(os.environ["E2E_CUT"]), "prompt": prompt}
open(os.environ["E2E_BODY"], "w", encoding="utf-8").write(json.dumps(body, ensure_ascii=False))
PY
RESPONSE="$OUT_DIR/response.json"
HTTP="$(curl -s -m 120 -o "$RESPONSE" -w "%{http_code}" -X POST "http://localhost:$PORT/api/webtoon-generations/$PARENT/revisions" \
  -H "Content-Type: application/json" -H "Authorization: Bearer $TOKEN" --data-binary "@$BODY")"
echo "응답 HTTP $HTTP: $(cat "$RESPONSE")"
if [ "$HTTP" != "200" ]; then
  echo "[끝] 수정이 시작되지 않았습니다. (위 응답의 code로 원인을 확인하세요)"; stop_server; exit 1
fi
REV="$(python -c 'import json,sys; print(json.load(open(sys.argv[1], encoding="utf-8"))["data"]["generationId"])' "$RESPONSE")"

echo "[4/6] 수정 건 $REV 의 상태를 개발 DB에서 읽어 기다립니다. (최대 약 3분)"
STATUS=""
for i in $(seq 1 36); do
  ROW="$(bash scripts/db-query.sh "SELECT status FROM webtoon_generations WHERE id = $REV" 1 2>/dev/null)"
  case "$ROW" in
    *SUCCEEDED*) STATUS="SUCCEEDED"; break ;;
    *FAILED*)    STATUS="FAILED"; break ;;
    *CANCELED*)  STATUS="CANCELED"; break ;;
  esac
  sleep 5
done
echo "최종 상태: ${STATUS:-(시간 초과, 아직 처리 중)}"

echo "[5/6] 결과를 확인합니다."
bash scripts/db-query.sh "SELECT id, parent_id, kind, target_cut, status, error_message, result_image_url, ai_requested_at FROM webtoon_generations WHERE id = $REV" 1 2>&1 | tail -n 4
curl -s -m 30 "http://localhost:$PORT/api/webtoon-generations/$REV" -H "Authorization: Bearer $TOKEN" > "$OUT_DIR/detail.json"
echo "D-2 응답: $(cut -c1-400 "$OUT_DIR/detail.json")"
RESULT_DIR="build/storage/dev/webtoon-result/$USER_ID/$REV"
if [ -d "$RESULT_DIR" ]; then
  echo "결과 파일 ($RESULT_DIR):"; ls -l "$RESULT_DIR" | awk '{print "  " $9 "  " $5 " bytes"}'
  cp "$RESULT_DIR"/*.png "$OUT_DIR"/ 2>/dev/null
fi
echo "서버 로그에서 컷 자르기 방식:"; grep -E "컷으로 잘랐습니다|이미지 생성 실패|생성 처리 중 오류" "$LOG" | tail -n 4

echo "[6/6] 서버를 종료합니다."
stop_server
echo "완료. 결과 이미지는 $OUT_DIR 에도 복사했습니다. 개발 DB에 수정 건 $REV 가 남아 있으니 Claude에게 알려 주세요."
