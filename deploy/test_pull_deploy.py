"""deploy/pull-deploy.py 테스트. 가짜 GitHub 서버를 띄워 실제 HTTP로 확인한다.

실행: python -m unittest deploy/test_pull_deploy.py -v   (저장소 루트에서)
"""
import hashlib
import importlib.util
import io
import json
import os
import sys
import tempfile
import threading
import time
import unittest
import zipfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("pull_deploy", os.path.join(HERE, "pull-deploy.py"))
pull_deploy = importlib.util.module_from_spec(spec)
spec.loader.exec_module(pull_deploy)


def make_jar(label):
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w") as z:
        z.writestr("META-INF/MANIFEST.MF", f"Manifest-Version: 1.0\nBuild: {label}\n")
    return buffer.getvalue()


class FakeGitHub:
    """/releases, /releases/assets/{id}, /blob/{id}(리다이렉트 대상), /health를 흉내 낸다."""

    def __init__(self):
        self.releases = []
        self.blobs = {}
        self.redirect = False
        self.healthy = True
        self.requests = []          # (경로, Authorization 헤더)
        self.asset_downloads = 0
        fake = self

        class Handler(BaseHTTPRequestHandler):
            def log_message(self, *args):
                pass

            def _send(self, code, body=b"", headers=None):
                self.send_response(code)
                for k, v in (headers or {}).items():
                    self.send_header(k, v)
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def do_GET(self):
                fake.requests.append((self.path, self.headers.get("Authorization")))
                if self.path.startswith("/repos/o/r/releases?"):
                    return self._send(200, json.dumps(fake.releases).encode(), {"Content-Type": "application/json"})
                if self.path.startswith("/repos/o/r/releases/assets/"):
                    asset_id = int(self.path.rsplit("/", 1)[1])
                    fake.asset_downloads += 1
                    if fake.redirect:
                        return self._send(302, b"", {"Location": f"/blob/{asset_id}"})
                    return self._send(200, fake.blobs[asset_id])
                if self.path.startswith("/blob/"):
                    return self._send(200, fake.blobs[int(self.path.rsplit("/", 1)[1])])
                if self.path == "/health":
                    return self._send(200 if fake.healthy else 500, b"ok")
                return self._send(404)

        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.url = f"http://127.0.0.1:{self.server.server_address[1]}"
        threading.Thread(target=self.server.serve_forever, daemon=True).start()

    def close(self):
        self.server.shutdown()
        self.server.server_close()

    def add_release(self, tag, jar, published, draft=False, bad_sha=False):
        base = len(self.blobs) + 1
        sha = hashlib.sha256(b"tampered" if bad_sha else jar).hexdigest()
        self.blobs[base] = jar
        self.blobs[base + 1] = f"{sha}  pettoon-backend.jar\n".encode()
        self.releases.insert(0, {
            "tag_name": tag, "draft": draft, "published_at": published,
            "assets": [{"id": base, "name": "pettoon-backend.jar"},
                       {"id": base + 1, "name": "pettoon-backend.jar.sha256"}],
        })


class PullDeployTest(unittest.TestCase):
    def setUp(self):
        self.fake = FakeGitHub()
        self.tmp = tempfile.TemporaryDirectory()
        root = self.tmp.name
        self.app_jar = os.path.join(root, "app", "app.jar")
        os.makedirs(os.path.dirname(self.app_jar))
        self.old_jar = make_jar("old")
        with open(self.app_jar, "wb") as f:
            f.write(self.old_jar)
        self.env = {
            "GITHUB_REPO": "o/r", "GITHUB_TOKEN": "secret-token", "API_BASE": self.fake.url,
            "APP_JAR": self.app_jar, "STATE_DIR": os.path.join(root, "state"),
            "RESTART_CMD": f'"{sys.executable}" -c "pass"', "HEALTH_URL": self.fake.url + "/health",
            "HEALTH_TIMEOUT": "2", "HEALTH_INTERVAL": "0.1",
        }

    def tearDown(self):
        self.fake.close()
        self.tmp.cleanup()

    def run_main(self, *args):
        return pull_deploy.main(list(args), environ=self.env)

    def state(self, name):
        path = os.path.join(self.env["STATE_DIR"], name)
        if not os.path.exists(path):
            return ""
        with open(path, encoding="utf-8") as f:
            return f.read().strip()

    def jar_bytes(self):
        with open(self.app_jar, "rb") as f:
            return f.read()

    def test_새_릴리스를_받아_교체하고_배포한_버전을_기록한다(self):
        new = make_jar("new")
        self.fake.add_release("dev-1-aaaaaaa", new, "2026-11-08T10:00:00Z")

        self.assertEqual(self.run_main(), 0)

        self.assertEqual(self.jar_bytes(), new)
        self.assertEqual(self.state("current_tag"), "dev-1-aaaaaaa")
        backups = os.listdir(os.path.join(self.env["STATE_DIR"], "backups"))
        self.assertEqual(len(backups), 1)

    def test_이미_배포한_버전이면_내려받지_않는다(self):
        self.fake.add_release("dev-1-aaaaaaa", make_jar("new"), "2026-11-08T10:00:00Z")
        self.run_main()
        downloads = self.fake.asset_downloads

        self.assertEqual(self.run_main(), 0)

        self.assertEqual(self.fake.asset_downloads, downloads)

    def test_체크섬이_다르면_교체하지_않고_같은_버전을_다시_시도하지_않는다(self):
        self.fake.add_release("dev-2-bbbbbbb", make_jar("new"), "2026-11-08T10:00:00Z", bad_sha=True)

        self.assertEqual(self.run_main(), 1)

        self.assertEqual(self.jar_bytes(), self.old_jar)
        self.assertEqual(self.state("failed_tag"), "dev-2-bbbbbbb")
        downloads = self.fake.asset_downloads
        self.run_main()
        self.assertEqual(self.fake.asset_downloads, downloads)

    def test_배포_뒤_health가_실패하면_이전_JAR로_되돌린다(self):
        self.fake.add_release("dev-3-ccccccc", make_jar("broken"), "2026-11-08T10:00:00Z")
        self.fake.healthy = False

        self.assertEqual(self.run_main(), 1)

        self.assertEqual(self.jar_bytes(), self.old_jar)
        self.assertEqual(self.state("failed_tag"), "dev-3-ccccccc")
        self.assertEqual(self.state("current_tag"), "")

    def test_실패한_버전보다_새_릴리스가_올라오면_다시_배포한다(self):
        self.fake.add_release("dev-3-ccccccc", make_jar("broken"), "2026-11-08T10:00:00Z")
        self.fake.healthy = False
        self.run_main()
        fixed = make_jar("fixed")
        self.fake.add_release("dev-4-ddddddd", fixed, "2026-11-08T11:00:00Z")
        self.fake.healthy = True

        self.assertEqual(self.run_main(), 0)

        self.assertEqual(self.jar_bytes(), fixed)
        self.assertEqual(self.state("current_tag"), "dev-4-ddddddd")
        self.assertEqual(self.state("failed_tag"), "")

    def test_draft와_다른_접두사_릴리스는_무시한다(self):
        self.fake.add_release("dev-5-eeeeeee", make_jar("draft"), "2026-11-08T12:00:00Z", draft=True)
        self.fake.add_release("v1.0.0", make_jar("other"), "2026-11-08T12:30:00Z")

        self.assertEqual(self.run_main(), 0)

        self.assertEqual(self.jar_bytes(), self.old_jar)
        self.assertEqual(self.fake.asset_downloads, 0)

    def test_PAUSE_파일이_있으면_배포하지_않는다(self):
        self.fake.add_release("dev-6-fffffff", make_jar("new"), "2026-11-08T10:00:00Z")
        os.makedirs(self.env["STATE_DIR"])
        open(os.path.join(self.env["STATE_DIR"], "PAUSE"), "w").close()

        self.assertEqual(self.run_main(), 0)

        self.assertEqual(self.jar_bytes(), self.old_jar)

    def test_리다이렉트된_다운로드에는_토큰을_보내지_않는다(self):
        self.fake.redirect = True
        self.fake.add_release("dev-7-1111111", make_jar("new"), "2026-11-08T10:00:00Z")

        self.assertEqual(self.run_main(), 0)

        api_calls = [auth for path, auth in self.fake.requests if path.startswith("/repos/")]
        blob_calls = [auth for path, auth in self.fake.requests if path.startswith("/blob/")]
        self.assertTrue(api_calls and all(a == "Bearer secret-token" for a in api_calls))
        self.assertTrue(blob_calls and all(a is None for a in blob_calls))

    def test_mark_current는_배포하지_않고_기록만_한다(self):
        self.fake.add_release("dev-8-2222222", make_jar("new"), "2026-11-08T10:00:00Z")

        self.assertEqual(self.run_main("--mark-current"), 0)

        self.assertEqual(self.state("current_tag"), "dev-8-2222222")
        self.assertEqual(self.jar_bytes(), self.old_jar)
        self.assertEqual(self.fake.asset_downloads, 0)

    def test_rollback은_가장_최근_백업으로_되돌린다(self):
        self.fake.add_release("dev-9-3333333", make_jar("new"), "2026-11-08T10:00:00Z")
        self.run_main()

        self.assertEqual(self.run_main("--rollback"), 0)

        self.assertEqual(self.jar_bytes(), self.old_jar)

    def test_rollback한_버전은_실패로_기록해_다시_배포하지_않는다(self):
        self.fake.add_release("dev-9-3333333", make_jar("new"), "2026-11-08T10:00:00Z")
        self.run_main()
        self.run_main("--rollback")
        downloads = self.fake.asset_downloads

        self.assertEqual(self.run_main(), 0)

        self.assertEqual(self.state("failed_tag"), "dev-9-3333333")
        self.assertEqual(self.fake.asset_downloads, downloads)
        self.assertEqual(self.jar_bytes(), self.old_jar)

    def test_check는_아무것도_바꾸지_않는다(self):
        self.fake.add_release("dev-10-4444444", make_jar("new"), "2026-11-08T10:00:00Z")

        self.assertEqual(self.run_main("--check"), 0)

        self.assertEqual(self.jar_bytes(), self.old_jar)
        self.assertEqual(self.fake.asset_downloads, 0)

    def test_백업은_설정한_개수만_남긴다(self):
        self.env["KEEP_BACKUPS"] = "2"
        for n in range(1, 5):
            self.fake.add_release(f"dev-{n}-x", make_jar(f"v{n}"), f"2026-11-08T1{n}:00:00Z")
            self.run_main()
            time.sleep(1.1)  # 백업 파일 이름이 초 단위라 겹치지 않게 한다

        backups = os.listdir(os.path.join(self.env["STATE_DIR"], "backups"))
        self.assertEqual(len(backups), 2)


if __name__ == "__main__":
    unittest.main()
