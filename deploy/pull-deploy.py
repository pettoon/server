#!/usr/bin/env python3
"""PETTOON 개발서버 자동 배포: 서버가 GitHub Release의 새 JAR를 가져와 교체한다.

GitHub Actions가 develop에 푸시될 때마다 JAR를 빌드해 `dev-<번호>-<커밋>` Release로 올린다.
이 스크립트는 서버에서 1분마다(systemd 타이머) 돌면서 새 Release가 있으면 아래 순서로 배포한다.

  1. JAR와 체크섬을 내려받아 검증한다
  2. 지금 JAR를 백업하고 새 JAR로 교체한다
  3. 서비스를 재시작하고 /health가 200이 될 때까지 기다린다
  4. 실패하면 백업한 JAR로 되돌리고, 같은 Release는 다시 시도하지 않는다

서버로 들어오는 연결은 없다(서버가 GitHub에 요청만 한다). 표준 라이브러리만 쓴다.

사용법
  pettoon-pull-deploy              새 Release가 있으면 배포 (타이머가 이렇게 실행)
  pettoon-pull-deploy --check      배포하지 않고 상태만 출력
  pettoon-pull-deploy --mark-current   최신 Release를 "이미 배포됨"으로만 기록
  pettoon-pull-deploy --rollback   가장 최근 백업 JAR로 되돌리고 재시작

설정은 환경변수(또는 /etc/pettoon/deploy.env)로 받는다. 토큰은 로그에 남기지 않는다.
"""
import argparse
import hashlib
import json
import os
import shlex
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile

try:
    import fcntl  # Linux 전용. 테스트(Windows)에서는 잠금을 건너뛴다.
except ImportError:  # pragma: no cover
    fcntl = None

DEFAULT_ENV_FILE = "/etc/pettoon/deploy.env"


def log(message):
    print(f"[pull-deploy] {message}", flush=True)


def load_env_file(path):
    """KEY=VALUE 줄만 읽는다. 이미 환경에 있는 값은 덮어쓰지 않는다."""
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, value = line.split("=", 1)
            value = value.strip().strip('"').strip("'")
            os.environ.setdefault(key.strip(), value)


class Config:
    def __init__(self, environ=None):
        env = os.environ if environ is None else environ
        self.repo = env.get("GITHUB_REPO", "")
        self.token = env.get("GITHUB_TOKEN", "")
        self.api = env.get("API_BASE", "https://api.github.com").rstrip("/")
        self.tag_prefix = env.get("TAG_PREFIX", "dev-")
        self.jar_asset = env.get("JAR_ASSET", "pettoon-backend.jar")
        self.sha_asset = env.get("SHA_ASSET", "pettoon-backend.jar.sha256")
        self.app_jar = env.get("APP_JAR", "/home/ubuntu/app/pettoon-backend-0.0.1-SNAPSHOT.jar")
        self.state_dir = env.get("STATE_DIR", "/var/lib/pettoon-deploy")
        self.restart_cmd = env.get("RESTART_CMD", "systemctl restart pettoon-backend")
        self.health_url = env.get("HEALTH_URL", "http://127.0.0.1:8080/health")
        self.health_timeout = float(env.get("HEALTH_TIMEOUT", "150"))
        self.health_interval = float(env.get("HEALTH_INTERVAL", "3"))
        self.keep_backups = int(env.get("KEEP_BACKUPS", "3"))
        self.http_timeout = float(env.get("HTTP_TIMEOUT", "30"))

    def validate(self):
        if not self.repo or "/" not in self.repo:
            raise SystemExit("GITHUB_REPO(예: pettoon/server)가 설정되지 않았습니다.")

    @property
    def backup_dir(self):
        return os.path.join(self.state_dir, "backups")

    def state_path(self, name):
        return os.path.join(self.state_dir, name)


# ---------------------------------------------------------------- 상태 파일

def read_state(cfg, name):
    try:
        with open(cfg.state_path(name), encoding="utf-8") as f:
            return f.read().strip()
    except FileNotFoundError:
        return ""


def write_state(cfg, name, value):
    os.makedirs(cfg.state_dir, exist_ok=True)
    with open(cfg.state_path(name), "w", encoding="utf-8") as f:
        f.write(value)


def clear_state(cfg, name):
    try:
        os.remove(cfg.state_path(name))
    except FileNotFoundError:
        pass


# ---------------------------------------------------------------- GitHub API

class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def _headers(cfg, accept):
    headers = {"Accept": accept, "User-Agent": "pettoon-pull-deploy", "X-GitHub-Api-Version": "2022-11-28"}
    if cfg.token:
        headers["Authorization"] = f"Bearer {cfg.token}"
    return headers


def api_get_json(cfg, path):
    request = urllib.request.Request(cfg.api + path, headers=_headers(cfg, "application/vnd.github+json"))
    with urllib.request.urlopen(request, timeout=cfg.http_timeout) as response:
        return json.load(response)


def download_asset(cfg, asset, dest):
    """Release 파일을 받는다. 다른 호스트(S3 등)로 넘어갈 때는 토큰을 보내지 않는다."""
    url = f"{cfg.api}/repos/{cfg.repo}/releases/assets/{asset['id']}"
    opener = urllib.request.build_opener(_NoRedirect)
    request = urllib.request.Request(url, headers=_headers(cfg, "application/octet-stream"))
    try:
        response = opener.open(request, timeout=cfg.http_timeout)
    except urllib.error.HTTPError as error:
        if error.code not in (301, 302, 303, 307, 308):
            raise
        location = error.headers.get("Location")
        if not location:
            raise
        # 서명된 주소는 그 자체가 권한이라 Authorization을 붙이면 거절된다.
        response = urllib.request.urlopen(
            urllib.request.Request(urllib.parse.urljoin(url, location), headers={"User-Agent": "pettoon-pull-deploy"}),
            timeout=cfg.http_timeout,
        )
    with response, open(dest, "wb") as out:
        shutil.copyfileobj(response, out, length=1024 * 1024)


def latest_release(cfg):
    """공개된(draft 아님) dev- Release 중 가장 최근 것."""
    releases = api_get_json(cfg, f"/repos/{cfg.repo}/releases?per_page=30")
    candidates = [
        r for r in releases
        if not r.get("draft") and str(r.get("tag_name", "")).startswith(cfg.tag_prefix)
    ]
    if not candidates:
        return None
    return max(candidates, key=lambda r: r.get("published_at") or r.get("created_at") or "")


def find_asset(release, name):
    for asset in release.get("assets", []):
        if asset.get("name") == name:
            return asset
    return None


# ---------------------------------------------------------------- 배포

def sha256_of(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def is_healthy(cfg):
    try:
        with urllib.request.urlopen(cfg.health_url, timeout=5) as response:
            return response.status == 200
    except Exception:
        return False


def wait_healthy(cfg):
    """연속 2번 200이 오면 정상. 시간 안에 안 되면 False."""
    deadline = time.monotonic() + cfg.health_timeout
    streak = 0
    while time.monotonic() < deadline:
        streak = streak + 1 if is_healthy(cfg) else 0
        if streak >= 2:
            return True
        time.sleep(cfg.health_interval)
    return False


def restart(cfg):
    result = subprocess.run(shlex.split(cfg.restart_cmd), capture_output=True, text=True)
    if result.returncode != 0:
        log(f"재시작 명령이 실패했습니다(exit {result.returncode}): {result.stderr.strip()[:300]}")
        return False
    return True


def backups(cfg):
    if not os.path.isdir(cfg.backup_dir):
        return []
    return sorted(os.path.join(cfg.backup_dir, n) for n in os.listdir(cfg.backup_dir) if n.endswith(".jar"))


def make_backup(cfg, label):
    if not os.path.exists(cfg.app_jar):
        return None
    os.makedirs(cfg.backup_dir, exist_ok=True)
    name = f"{time.strftime('%Y%m%d-%H%M%S')}-{label or 'unknown'}.jar"
    path = os.path.join(cfg.backup_dir, name)
    shutil.copy2(cfg.app_jar, path)
    for old in backups(cfg)[:-cfg.keep_backups]:
        os.remove(old)
    return path


def install_jar(cfg, source):
    """같은 폴더에 새 파일을 만들고 이름만 바꿔 교체한다. 소유자와 권한은 기존 JAR를 따른다."""
    staging = cfg.app_jar + ".new"
    shutil.copyfile(source, staging)
    if os.path.exists(cfg.app_jar):
        shutil.copymode(cfg.app_jar, staging)
        if hasattr(os, "chown"):
            info = os.stat(cfg.app_jar)
            try:
                os.chown(staging, info.st_uid, info.st_gid)
            except PermissionError:
                pass
    os.replace(staging, cfg.app_jar)


def fetch_and_verify(cfg, release, workdir):
    jar_asset = find_asset(release, cfg.jar_asset)
    sha_asset = find_asset(release, cfg.sha_asset)
    if not jar_asset or not sha_asset:
        raise RuntimeError(f"Release {release['tag_name']}에 {cfg.jar_asset} 또는 {cfg.sha_asset}가 없습니다.")

    jar_path = os.path.join(workdir, "app.jar")
    sha_path = os.path.join(workdir, "app.sha256")
    download_asset(cfg, jar_asset, jar_path)
    download_asset(cfg, sha_asset, sha_path)

    with open(sha_path, encoding="utf-8") as f:
        expected = f.read().split()[0].lower()
    actual = sha256_of(jar_path)
    if actual != expected:
        raise RuntimeError("체크섬이 맞지 않습니다. 다운로드가 손상되었거나 변조되었습니다.")
    if not zipfile.is_zipfile(jar_path):
        raise RuntimeError("내려받은 파일이 JAR(zip) 형식이 아닙니다.")
    return jar_path


def rollback(cfg, reason):
    candidates = backups(cfg)
    if not candidates:
        log("되돌릴 백업 JAR가 없습니다. 수동 확인이 필요합니다.")
        return False
    latest = candidates[-1]
    log(f"{reason} -> 백업으로 되돌립니다: {os.path.basename(latest)}")
    install_jar(cfg, latest)
    ok = restart(cfg) and wait_healthy(cfg)
    log("되돌린 뒤 서비스가 정상입니다." if ok else "되돌렸지만 서비스가 아직 정상이 아닙니다. 수동 확인이 필요합니다.")
    return ok


def deploy(cfg, release):
    tag = release["tag_name"]
    log(f"새 버전을 배포합니다: {tag}")
    os.makedirs(os.path.join(cfg.state_dir, "tmp"), exist_ok=True)
    with tempfile.TemporaryDirectory(dir=os.path.join(cfg.state_dir, "tmp")) as workdir:
        try:
            new_jar = fetch_and_verify(cfg, release, workdir)
        except Exception as error:  # 받기·검증 실패는 서비스를 건드리기 전이라 되돌릴 것이 없다.
            log(f"ERROR 내려받기/검증 실패: {error}")
            write_state(cfg, "failed_tag", tag)
            return 1

        backup = make_backup(cfg, read_state(cfg, "current_tag"))
        install_jar(cfg, new_jar)
        started = restart(cfg)
        healthy = started and wait_healthy(cfg)

    if healthy:
        write_state(cfg, "current_tag", tag)
        clear_state(cfg, "failed_tag")
        log(f"배포 완료: {tag}")
        return 0

    log(f"ERROR {tag} 배포 후 /health가 정상이 되지 않았습니다 (제한 {int(cfg.health_timeout)}초)")
    write_state(cfg, "failed_tag", tag)
    if backup:
        rollback(cfg, f"{tag} 실패")
    else:
        log("백업이 없어 되돌리지 못했습니다(이전 JAR가 없었음).")
    return 1


# ---------------------------------------------------------------- 명령

def cmd_check(cfg):
    release = latest_release(cfg)
    current = read_state(cfg, "current_tag") or "(없음)"
    failed = read_state(cfg, "failed_tag") or "(없음)"
    paused = os.path.exists(cfg.state_path("PAUSE"))
    log(f"현재 배포된 버전: {current}")
    log(f"마지막 실패 버전: {failed}")
    log(f"자동 배포: {'일시 중지(PAUSE 파일 있음)' if paused else '동작 중'}")
    if release is None:
        log(f"'{cfg.tag_prefix}'로 시작하는 Release가 없습니다.")
        return 0
    tag = release["tag_name"]
    if tag == read_state(cfg, "current_tag"):
        log(f"최신 Release {tag}: 이미 배포됨")
    elif tag == read_state(cfg, "failed_tag"):
        log(f"최신 Release {tag}: 이전에 실패해서 건너뜀 (더 새 Release가 올라오면 다시 시도)")
    else:
        log(f"최신 Release {tag}: 배포 대기 중")
    return 0


def cmd_mark_current(cfg):
    release = latest_release(cfg)
    if release is None:
        log("기록할 Release가 없습니다.")
        return 1
    write_state(cfg, "current_tag", release["tag_name"])
    clear_state(cfg, "failed_tag")
    log(f"배포하지 않고 현재 버전으로 기록했습니다: {release['tag_name']}")
    return 0


def cmd_rollback(cfg):
    """되돌린 버전은 실패로 기록해, 타이머가 1분 뒤 같은 Release를 다시 배포하지 않게 한다."""
    rolled_back_tag = read_state(cfg, "current_tag")
    if not rolled_back_tag:
        release = latest_release(cfg)
        rolled_back_tag = release["tag_name"] if release else ""
    ok = rollback(cfg, "수동 요청")
    if ok:
        write_state(cfg, "current_tag", "")
        if rolled_back_tag:
            write_state(cfg, "failed_tag", rolled_back_tag)
            log(f"{rolled_back_tag}는 실패로 기록했습니다. 더 새 Release가 올라오면 다시 배포합니다.")
    return 0 if ok else 1


def cmd_auto(cfg):
    if os.path.exists(cfg.state_path("PAUSE")):
        return 0
    release = latest_release(cfg)
    if release is None:
        return 0
    tag = release["tag_name"]
    if tag in (read_state(cfg, "current_tag"), read_state(cfg, "failed_tag")):
        return 0
    return deploy(cfg, release)


def acquire_lock(cfg):
    os.makedirs(cfg.state_dir, exist_ok=True)
    handle = open(cfg.state_path("lock"), "w")
    if fcntl is not None:
        try:
            fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            log("다른 배포가 실행 중이라 건너뜁니다.")
            handle.close()
            return None
    return handle


def main(argv=None, environ=None):
    parser = argparse.ArgumentParser(description="PETTOON 개발서버 자동 배포")
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--check", action="store_true", help="배포하지 않고 상태만 출력")
    group.add_argument("--mark-current", action="store_true", help="최신 Release를 이미 배포된 것으로 기록")
    group.add_argument("--rollback", action="store_true", help="가장 최근 백업 JAR로 되돌림")
    parser.add_argument("--env-file", default=DEFAULT_ENV_FILE, help="설정 파일 경로")
    args = parser.parse_args(argv)

    if environ is None:
        if os.path.exists(args.env_file):
            load_env_file(args.env_file)
        cfg = Config()
    else:
        cfg = Config(environ)
    cfg.validate()

    lock = acquire_lock(cfg)
    if lock is None:
        return 0
    try:
        if args.check:
            return cmd_check(cfg)
        if args.mark_current:
            return cmd_mark_current(cfg)
        if args.rollback:
            return cmd_rollback(cfg)
        return cmd_auto(cfg)
    except urllib.error.HTTPError as error:  # URLError의 하위 클래스라 먼저 처리한다
        log(f"GitHub API 오류 HTTP {error.code} (토큰 권한과 만료를 확인하세요)")
        return 1
    except urllib.error.URLError as error:
        log(f"GitHub에 연결하지 못했습니다(다음 주기에 다시 시도): {getattr(error, 'reason', error)}")
        return 0
    finally:
        lock.close()


if __name__ == "__main__":
    sys.exit(main())
