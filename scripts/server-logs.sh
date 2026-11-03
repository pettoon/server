#!/usr/bin/env bash
# 개발서버(EC2) 앱 로그를 읽기 전용으로 조회합니다. 프로젝트 루트에서 실행하세요.
#   bash scripts/server-logs.sh [-n 줄수] [--since "30 min ago"] [--grep 패턴] [--errors] [--status]
#
# 접속 정보는 환경변수로 받습니다. (파일에 적지 않습니다)
#   PETTOON_SSH_KEY   SSH 개인키 경로 (필수)
#   PETTOON_SSH_HOST  접속 대상 (기본 logviewer@13.237.146.48, 로그 읽기 전용 계정)
#
# 서버에서는 아래 두 명령만 실행합니다. 다른 명령은 받지 않습니다.
#   journalctl -u pettoon-backend ...   (앱 로그)
#   systemctl is-active / show pettoon-backend (--status, 상태와 시작 시각만)
# 출력은 토큰·서명·키처럼 보이는 값을 가려서 돌려줍니다.
set -euo pipefail

HOST="${PETTOON_SSH_HOST:-logviewer@13.237.146.48}"
KEY="${PETTOON_SSH_KEY:-}"
UNIT="pettoon-backend"
LINES=200
SINCE=""
GREP=""
ERRORS=0
STATUS=0

usage() { sed -n '2,12p' "$0" | sed 's/^# \{0,1\}//'; exit "${1:-2}"; }

while [ $# -gt 0 ]; do
  case "$1" in
    -n) LINES="${2:-}"; shift 2 ;;
    --since) SINCE="${2:-}"; shift 2 ;;
    --grep) GREP="${2:-}"; shift 2 ;;
    --errors) ERRORS=1; shift ;;
    --status) STATUS=1; shift ;;
    -h|--help) usage 0 ;;
    *) echo "[거부] 알 수 없는 옵션: $1" >&2; usage 2 ;;
  esac
done

[[ "$LINES" =~ ^[0-9]+$ ]] && [ "$LINES" -ge 1 ] && [ "$LINES" -le 2000 ] || { echo "[거부] -n은 1~2000 사이 숫자여야 합니다." >&2; exit 2; }
if [ -n "$SINCE" ] && ! [[ "$SINCE" =~ ^[0-9A-Za-z:\ .-]{1,40}$ ]]; then
  echo "[거부] --since에 허용되지 않는 문자가 있습니다. 예: \"30 min ago\", \"2026-11-03 09:00\"" >&2; exit 2
fi
# 패턴은 서버에서 작은따옴표 안에 들어가므로, 따옴표를 깨거나 명령으로 해석될 수 있는 문자는 받지 않는다.
if [ -n "$GREP" ]; then
  [ "${#GREP}" -le 80 ] || { echo "[거부] --grep은 80자 이하여야 합니다." >&2; exit 2; }
  case "$GREP" in
    *\'*|*\"*|*\`*|*\$*|*\\*|*\;*|*\|*|*\&*|*\<*|*\>*|*$'\n'*)
      echo "[거부] --grep에 허용되지 않는 문자가 있습니다. (' \" \` \$ \\ ; | & < > 및 줄바꿈은 쓸 수 없음)" >&2; exit 2 ;;
  esac
fi

[ -n "$KEY" ] || { echo "[설정 오류] PETTOON_SSH_KEY 환경변수에 SSH 개인키 경로를 지정하세요." >&2; exit 5; }
[ -r "$KEY" ] || { echo "[설정 오류] PETTOON_SSH_KEY 경로의 파일을 읽을 수 없습니다." >&2; exit 5; }
command -v ssh >/dev/null 2>&1 || { echo "[설정 오류] ssh 명령이 없습니다." >&2; exit 5; }

if [ "$STATUS" -eq 1 ]; then
  REMOTE="systemctl is-active $UNIT; systemctl show $UNIT -p ActiveEnterTimestamp -p NRestarts -p MainPID"
else
  REMOTE="journalctl -u $UNIT --no-pager -o short-iso -n $LINES"
  [ -n "$SINCE" ] && REMOTE="$REMOTE --since '$SINCE'"
  # 앱 로그는 모두 같은 journald 우선순위로 기록되어 -p로는 거를 수 없다. 로그 문구의 레벨로 거른다.
  [ "$ERRORS" -eq 1 ] && REMOTE="$REMOTE | grep -a -E ' (WARN|ERROR) [0-9]+ --- ' | tail -n $LINES"
  [ -n "$GREP" ] && REMOTE="$REMOTE | grep -a -E -i -- '$GREP' | tail -n $LINES"
fi

ssh -i "$KEY" -o BatchMode=yes -o ConnectTimeout=10 -o StrictHostKeyChecking=yes "$HOST" "$REMOTE" 2>&1 \
  | sed -E \
      -e 's/(Bearer )[A-Za-z0-9._~+\/=-]+/\1***/g' \
      -e 's/(X-Amz-(Signature|Credential|Security-Token)=)[^& "]+/\1***/g' \
      -e 's/sk-[A-Za-z0-9_-]{10,}/sk-***/g' \
      -e 's/((password|passwd|secret|token|api[-_]?key)[=:] ?)[^ ,"]+/\1***/Ig'
