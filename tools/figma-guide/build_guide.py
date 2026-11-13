# -*- coding: utf-8 -*-
"""Figma 화면 PNG에 번호 마커를 올리고, 번호별 API 설명이 든 가이드 HTML을 만든다.

실행: python -I tools/figma-guide/build_guide.py
입력: docs/figma-screens/<Figma 내보내기 폴더>/*.png  (가로 824px = 2x 화면 프레임만 사용)
출력: docs/figma-screens/annotated/sNN.jpg  (마커 이미지)
      docs/앱_화면별_API_연동_가이드.html     (이미지를 포함한 한 파일)
      docs/figma-screens/annotated/page_fragment.html  (Artifact 게시용, <html> 없는 조각)
"""
import base64
import html
import io
import os
import re
import sys

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import guide_data as gd  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SRC = os.path.join(ROOT, "docs", "figma-screens")
OUT_IMG = os.path.join(SRC, "annotated")
OUT_HTML = os.path.join(ROOT, "docs", "앱_화면별_API_연동_가이드.html")
OUT_FRAGMENT = os.path.join(OUT_IMG, "page_fragment.html")

MARK = (240, 90, 40)       # 마커 색 (회색조 화면에서 눈에 띄는 주황)
FONT = r"C:\Windows\Fonts\malgunbd.ttf"


def collect_screens():
    """Figma가 내보낸 폴더에서 화면 프레임(가로 824px, 세로 1800px 이상)을 같은 순서로 모은다."""
    found = []
    for folder in sorted(d for d in os.listdir(SRC) if os.path.isdir(os.path.join(SRC, d)) and d != "annotated"):
        for name in sorted(os.listdir(os.path.join(SRC, folder))):
            if not name.lower().endswith(".png"):
                continue
            path = os.path.join(SRC, folder, name)
            with Image.open(path) as im:
                w, h = im.size
            if w == 824 and h >= 1800:
                found.append(path)
    return found


def draw_markers(path, markers, out_path):
    with Image.open(path) as im:
        im = im.convert("RGB")
    draw = ImageDraw.Draw(im)
    font = ImageFont.truetype(FONT, 26)
    r = 22
    for m in markers:
        cx, cy = m["x"] * 2, m["y"] * 2
        cx = min(max(cx, r + 4), im.width - r - 4)
        cy = min(max(cy, r + 4), im.height - r - 4)
        draw.ellipse((cx - r - 3, cy - r - 3, cx + r + 3, cy + r + 3), fill=(255, 255, 255))
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), fill=MARK)
        draw.text((cx, cy - 1), str(m["n"]), font=font, fill=(255, 255, 255), anchor="mm")
    im.save(out_path, "JPEG", quality=82, optimize=True)


# ---------------------------------------------------------------------------
# HTML
# ---------------------------------------------------------------------------
def fmt(text):
    """줄바꿈, `코드`, **굵게**만 지원하는 작은 서식."""
    out = html.escape(text)
    out = re.sub(r"`([^`]+)`", r"<code>\1</code>", out)
    out = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", out)
    return out.replace("\n", "<br>")


def method_pill(method):
    return f'<span class="m {method.lower()}">{method}</span>'


def render_marker(sid, m):
    parts = [f'<li class="mk" id="{sid}-{m["n"]}"><span class="n">{m["n"]}</span><div class="mkb">']
    parts.append(f'<p class="act">{fmt(m["action"])}</p>')
    for method, path in m["calls"]:
        parts.append(f'<div class="call">{method_pill(method)}<code class="path">{html.escape(path)}</code></div>')
    rows = []
    for label, key in (("요청", "req"), ("응답", "res"), ("오류", "err")):
        if m[key]:
            rows.append(f"<dt>{label}</dt><dd>{fmt(m[key])}</dd>")
    if rows:
        parts.append("<dl>" + "".join(rows) + "</dl>")
    if m["note"]:
        parts.append(f'<p class="note">{fmt(m["note"])}</p>')
    if not m["calls"] and not rows and not m["note"]:
        parts.append('<p class="note">서버 호출 없음.</p>')
    parts.append("</div></li>")
    return "".join(parts)


def render_screen(screen, img_b64):
    sid = screen["id"]
    head = (
        f'<header class="sh"><span class="sid">{html.escape(screen.get("label") or sid.upper())}</span>'
        f'<h3>{html.escape(screen["title"])}</h3>'
        f'<span class="frame">Figma · {html.escape(screen["frame"])}</span></header>'
    )
    intro = f'<p class="intro">{fmt(screen["intro"])}</p>' if screen["intro"] else ""
    markers = "".join(render_marker(sid, m) for m in screen["markers"])
    if img_b64 is None:  # 화면 이미지가 없는 구간: 번호 목록만 보여 준다
        return (
            f'<section class="screen" id="{sid}">{head}{intro}<div class="cols noimg">'
            f'<ol class="mks">{markers}</ol></div></section>'
        )
    if isinstance(screen["img"], str):  # 화면 여러 장을 가로로 이은 이미지: 이미지를 위에 두고 번호 목록을 아래에 둔다
        return (
            f'<section class="screen" id="{sid}">{head}{intro}'
            f'<figure class="strip"><img src="data:image/jpeg;base64,{img_b64}" '
            f'alt="{html.escape(screen["title"])} 화면 4장, 번호 마커 포함" width="820"></figure>'
            f'<div class="cols noimg"><ol class="mks">{markers}</ol></div></section>'
        )
    return (
        f'<section class="screen" id="{sid}">{head}{intro}<div class="cols">'
        f'<figure><img src="data:image/jpeg;base64,{img_b64}" alt="{html.escape(screen["title"])} 화면, 번호 마커 포함" '
        f'width="412"></figure>'
        f'<ol class="mks">{markers}</ol></div></section>'
    )


COMMON = [
    ("서버 주소", "개발서버의 Swagger 화면(`/swagger-ui/index.html`) 위쪽 Servers에 적힌 주소를 씁니다. 아래 경로는 모두 그 주소 뒤에 붙입니다."),
    ("인증", "`/api/auth/**`를 뺀 모든 `/api/**` 요청에 `Authorization: Bearer {accessToken}` 헤더를 붙입니다. 토큰이 없거나 만료되면 401(`2008`·`2005`·`2004`)입니다."),
    ("응답 틀", "성공은 HTTP 200에 `{\"success\":true,\"code\":200,\"message\":\"요청에 성공했습니다.\",\"data\":{…}}`입니다. 이 가이드의 \"응답\"은 모두 `data` 안의 값입니다."),
    ("오류 응답", "HTTP 상태와 함께 `{\"success\":false,\"code\":4003,\"message\":\"…\",\"data\":null}`가 옵니다. 앱은 `code`로 분기하고 `message`는 그대로 보여 줘도 됩니다. 일부 오류는 `data`에 상세가 들어 있습니다(`4002`, `4015`)."),
    ("이미지 주소", "응답의 이미지 주소는 임시 주소입니다(기본 60분). 저장해 두지 말고 필요할 때 다시 받으세요. 올릴 때의 `uploadUrl`은 5분만 유효합니다."),
    ("날짜", "`yyyy-MM-dd`, 한국 시간입니다. 만화는 하루에 한 개이고, 만화의 기록 날짜는 만들기를 시작한 날입니다. 오늘 날짜만 새로 만들 수 있고, 재생성은 그 만화의 날짜로 만듭니다."),
    ("생성 한도", "사용자당 하루 2회, 한 달 20회(컷 수정 포함), 1분에 10회까지입니다. 한도를 넘으면 429(`4003`·`4004`·`4005`)이고, 서비스 전체 월 예산을 다 쓰면 503(`4006`)입니다."),
    ("사진 비율", "서버는 올린 사진을 가로:세로 2:1로 가운데를 맞춰 씁니다. 앱이 2:1로 잘라 올리면 잘리는 곳이 없습니다(S08, 요확인 1)."),
]

FLOW = [
    ("사진 3장 올리기", "S08", "`POST /api/files/presigned-url` → `PUT {uploadUrl}` (사진마다 반복)"),
    ("만들기 시작", "S10", "`POST /api/webtoon-generations`"),
    ("완성될 때까지 기다리기", "S11", "`GET /api/webtoon-generations/{id}`를 2~3초마다 (중단은 `POST …/cancel`)"),
    ("컷 고치기(선택)", "S16", "`POST …/{id}/revisions` → `GET …/{revisionId}` → `POST …/{revisionId}/select`"),
    ("일기 쓰고 저장", "S13", "`POST /api/webtoons`"),
]

CSS = """
:root {
  /* 레이아웃: 위에 공통 규칙, 아래로 화면별 구간. 구간마다 왼쪽에 마커가 붙은 화면, 오른쪽에 번호별 호출. */
  --bg: #F5F6F8;
  --surface: #FFFFFF;
  --fg: #15171C;
  --muted: #5A6170;
  --line: #E1E4EA;
  --code-bg: #EDEFF3;
  --accent: #D9481C;
  --accent-fg: #FFFFFF;
  --get: #11805A;
  --post: #2058D6;
  --put: #A0661A;
  --patch: #7440D4;
  --delete: #CC3636;
  --font-body: "Noto Sans KR", "Apple SD Gothic Neo", "Malgun Gothic", system-ui, sans-serif;
  --font-mono: "JetBrains Mono", ui-monospace, "SFMono-Regular", Consolas, monospace;
}
@media (prefers-color-scheme: dark) {
  :root:not([data-theme="light"]) {
    --bg: #111317; --surface: #1A1D23; --fg: #ECEEF2; --muted: #9AA2B1; --line: #2A2E37;
    --code-bg: #242830; --accent: #FF7A4A; --accent-fg: #1A1D23;
    --get: #43C592; --post: #6B9BFF; --put: #E3A24B; --patch: #AE8CFF; --delete: #FF7A7A;
    color-scheme: dark;
  }
}
:root[data-theme="dark"] {
  --bg: #111317; --surface: #1A1D23; --fg: #ECEEF2; --muted: #9AA2B1; --line: #2A2E37;
  --code-bg: #242830; --accent: #FF7A4A; --accent-fg: #1A1D23;
  --get: #43C592; --post: #6B9BFF; --put: #E3A24B; --patch: #AE8CFF; --delete: #FF7A7A;
  color-scheme: dark;
}
* { box-sizing: border-box; }
body {
  background: var(--bg); color: var(--fg); font-family: var(--font-body); font-size: 15px; line-height: 1.65;
  padding-left: max(16px, env(safe-area-inset-left, 0px)); padding-right: max(16px, env(safe-area-inset-right, 0px));
  padding-block: 0 64px; word-break: keep-all; overflow-wrap: anywhere;
}
body::before { content: ""; position: fixed; inset: 0 0 auto; height: env(safe-area-inset-top, 0px); z-index: 30; background: var(--bg); }
.wrap { max-width: 1120px; margin: 0 auto; }
code { font-family: var(--font-mono); font-size: 0.88em; background: var(--code-bg); padding: 1px 5px; border-radius: 4px; overflow-wrap: anywhere; }
strong { font-weight: 700; }
a { color: var(--post); }

.top { padding-block: 32px 8px; }
.top h1 { font-size: clamp(24px, 4vw, 34px); line-height: 1.25; margin: 0 0 8px; text-wrap: balance; }
.top p { margin: 0; color: var(--muted); max-width: 68ch; }

.nav { position: sticky; top: env(safe-area-inset-top, 0px); z-index: 20; background: var(--bg); border-bottom: 1px solid var(--line); margin-inline: calc(-1 * max(16px, env(safe-area-inset-left, 0px))); padding: 10px max(16px, env(safe-area-inset-left, 0px)); }
.nav ul { display: flex; gap: 8px; list-style: none; margin: 0 auto; padding: 0; max-width: 1120px; overflow-x: auto; }
.nav a { display: block; white-space: nowrap; padding: 5px 12px; border: 1px solid var(--line); border-radius: 999px; color: var(--fg); text-decoration: none; font-size: 13px; background: var(--surface); }
.nav a:hover, .nav a:focus-visible { border-color: var(--accent); outline: none; }

h2 { font-size: 22px; margin: 48px 0 16px; text-wrap: balance; scroll-margin-top: 64px; }
.rules { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr)); gap: 12px; }
.rule { background: var(--surface); border: 1px solid var(--line); border-radius: 10px; padding: 14px 16px; min-width: 0; }
.rule h4 { margin: 0 0 4px; font-size: 14px; }
.rule p { margin: 0; color: var(--muted); font-size: 14px; }

.flow { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; counter-reset: step; }
.flow li { display: grid; grid-template-columns: 28px minmax(0, 1fr); gap: 4px 12px; background: var(--surface); border: 1px solid var(--line); border-radius: 10px; padding: 12px 14px; counter-increment: step; }
.flow li::before { content: counter(step); grid-row: span 2; width: 28px; height: 28px; border-radius: 50%; background: var(--fg); color: var(--bg); display: grid; place-items: center; font-weight: 700; font-size: 13px; }
.flow b { font-weight: 700; }
.flow .via { color: var(--muted); font-size: 13px; }
.flow .via a { color: inherit; }

.screen { margin-top: 28px; padding-top: 24px; border-top: 1px solid var(--line); scroll-margin-top: 64px; }
.sh { display: flex; flex-wrap: wrap; align-items: baseline; gap: 4px 12px; margin-bottom: 8px; }
.sid { font-family: var(--font-mono); font-size: 12px; font-weight: 700; background: var(--fg); color: var(--bg); border-radius: 4px; padding: 2px 7px; }
.sh h3 { margin: 0; font-size: 18px; text-wrap: balance; }
.frame { color: var(--muted); font-size: 12.5px; }
.intro { margin: 0 0 12px; color: var(--muted); max-width: 70ch; }
.cols { display: grid; grid-template-columns: minmax(0, 340px) minmax(0, 1fr); gap: 20px 28px; align-items: start; }
figure { margin: 0; position: sticky; top: calc(env(safe-area-inset-top, 0px) + 64px); }
figure img { display: block; width: 100%; height: auto; max-width: 100%; border: 1px solid var(--line); border-radius: 12px; background: #fff; }
.cols.noimg { grid-template-columns: minmax(0, 1fr); }
figure.strip { position: static; overflow-x: auto; max-width: 100%; margin: 0 0 14px; }
figure.strip img { width: 820px; max-width: none; }
.mks { list-style: none; margin: 0; padding: 0; display: grid; gap: 10px; min-width: 0; }
.mk { display: grid; grid-template-columns: 28px minmax(0, 1fr); gap: 12px; background: var(--surface); border: 1px solid var(--line); border-radius: 10px; padding: 12px 14px; }
.n { width: 26px; height: 26px; border-radius: 50%; background: var(--accent); color: var(--accent-fg); display: grid; place-items: center; font-weight: 700; font-size: 13px; font-variant-numeric: tabular-nums; }
.mkb { min-width: 0; }
.act { margin: 2px 0 6px; font-weight: 600; }
.call { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin: 6px 0; }
.m { font-family: var(--font-mono); font-size: 12px; font-weight: 700; padding: 1px 8px; border-radius: 4px; color: var(--c); border: 1px solid var(--c); background: color-mix(in srgb, var(--c) 10%, transparent); }
.m.get { --c: var(--get); } .m.post { --c: var(--post); } .m.put { --c: var(--put); } .m.patch { --c: var(--patch); } .m.delete { --c: var(--delete); }
.path { font-size: 13.5px; font-weight: 600; background: transparent; padding: 0; }
dl { display: grid; grid-template-columns: 40px minmax(0, 1fr); gap: 6px 10px; margin: 8px 0 0; font-size: 14px; }
dt { color: var(--muted); font-weight: 600; }
dd { margin: 0; min-width: 0; }
.note { margin: 8px 0 0; color: var(--muted); font-size: 13.5px; }

.open { display: grid; gap: 8px; margin: 0; padding: 0; list-style: none; counter-reset: o; }
.open li { background: var(--surface); border: 1px solid var(--line); border-radius: 10px; padding: 12px 14px; counter-increment: o; }
.open b::before { content: counter(o) ". "; }
.open p { margin: 4px 0 0; color: var(--muted); font-size: 14px; }

.tbl { overflow-x: auto; border: 1px solid var(--line); border-radius: 10px; background: var(--surface); }
table { border-collapse: collapse; width: 100%; font-size: 14px; }
th, td { text-align: left; padding: 8px 12px; border-bottom: 1px solid var(--line); vertical-align: top; }
th { color: var(--muted); font-weight: 600; font-size: 12.5px; }
tr:last-child td { border-bottom: 0; }
td:first-child { font-family: var(--font-mono); font-weight: 600; white-space: nowrap; }
.foot { margin-top: 40px; color: var(--muted); font-size: 13px; }

@media (max-width: 860px) {
  .cols { grid-template-columns: minmax(0, 1fr); }
  figure { position: static; max-width: 340px; }
}
@media (max-width: 480px) {
  dl { grid-template-columns: minmax(0, 1fr); gap: 0; }
  dt { margin-top: 6px; }
}
"""

FONTS = '<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Noto+Sans+KR:wght@400;600;700&family=JetBrains+Mono:wght@500;700&display=swap">'


def build_body(rendered):
    chapters = []
    for s in gd.SCREENS:
        if s["chapter"] not in chapters:
            chapters.append(s["chapter"])
    ids = {"홈·캘린더": "ch1", "만화 생성": "ch2", "상세·재생성·수정": "ch3", "갤러리·앨범": "ch4"}

    nav = ['<li><a href="#common">공통 규칙</a></li>']
    for c in chapters:
        nav.append(f'<li><a href="#{ids[c]}">{html.escape(c)}</a></li>')
    nav.append('<li><a href="#open">요확인</a></li>')
    nav.append('<li><a href="#errors">오류 코드</a></li>')

    parts = [
        '<div class="wrap">',
        '<header class="top"><h1>PETTOON 앱 화면별 API 연동 가이드</h1>'
        '<p>Figma <code>1P_Final Version</code>의 홈, 만화 생성, 갤러리 화면에 번호를 붙이고, 번호마다 앱이 부르는 API를 '
        '동작 → 호출 → 요청 → 응답 → 오류 순서로 적었습니다. 2026-11-03 서버 코드 기준입니다.</p></header>',
        f'<nav class="nav" aria-label="구간 이동"><ul>{"".join(nav)}</ul></nav>',
        '<h2 id="common">공통 규칙</h2><div class="rules">'
        + "".join(f'<div class="rule"><h4>{html.escape(t)}</h4><p>{fmt(b)}</p></div>' for t, b in COMMON)
        + "</div>",
        '<h2>만화 만들기 순서</h2><ol class="flow">'
        + "".join(
            f'<li><b>{html.escape(t)}</b><span class="via">{fmt(v)} · <a href="#{sid.lower()}">{sid} 화면</a></span></li>'
            for t, sid, v in FLOW
        )
        + "</ol>",
    ]
    last = None
    for s in gd.SCREENS:
        if s["chapter"] != last:
            parts.append(f'<h2 id="{ids[s["chapter"]]}">{html.escape(s["chapter"])}</h2>')
            last = s["chapter"]
        parts.append(rendered[s["id"]])
    parts.append(
        '<h2 id="open">요확인</h2><ol class="open">'
        + "".join(f"<li><b>{html.escape(t)}</b><p>{fmt(b)}</p></li>" for t, b in gd.OPEN_ITEMS)
        + "</ol>"
    )
    parts.append(
        '<h2 id="errors">오류 코드</h2><div class="tbl"><table><thead><tr><th>code</th><th>HTTP</th><th>뜻</th></tr></thead><tbody>'
        + "".join(f"<tr><td>{html.escape(c)}</td><td>{h}</td><td>{fmt(t)}</td></tr>" for c, h, t in gd.ERROR_TABLE)
        + "</tbody></table></div>"
    )
    parts.append(
        '<p class="foot">경로와 필드 이름은 개발서버 Swagger와 같습니다. 어긋나는 곳이 있으면 Swagger가 맞습니다.</p></div>'
    )
    return "".join(parts)


def main():
    os.makedirs(OUT_IMG, exist_ok=True)
    sources = collect_screens()
    print(f"화면 프레임 {len(sources)}개")
    rendered = {}
    for s in gd.SCREENS:
        if s["img"] is None:
            rendered[s["id"]] = render_screen(s, None)
            print(s["id"], "이미지 없음")
            continue
        if isinstance(s["img"], str):  # 가이드 폴더 안의 이미지 파일(좌표는 1x, 파일은 2x)
            path = os.path.join(os.path.dirname(os.path.abspath(__file__)), s["img"])
        else:
            path = sources[s["img"] - 1]
        out = os.path.join(OUT_IMG, f'{s["id"]}.jpg')
        draw_markers(path, s["markers"], out)
        with open(out, "rb") as f:
            b64 = base64.b64encode(f.read()).decode("ascii")
        rendered[s["id"]] = render_screen(s, b64)
        print(s["id"], os.path.basename(path), os.path.getsize(out) // 1024, "KB")

    body = build_body(rendered)
    title = "<title>PETTOON 화면별 API 가이드</title>"
    meta = '<meta name="claude:viewport-fit-sides" content="cover">'
    fragment = f"{title}\n{meta}\n{FONTS}\n<style>{CSS}</style>\n{body}\n"
    with open(OUT_FRAGMENT, "w", encoding="utf-8", newline="\n") as f:
        f.write(fragment)
    full = (
        '<!doctype html>\n<html lang="ko"><head><meta charset="utf-8">'
        '<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">\n'
        f"{title}\n{FONTS}\n<style>{CSS}</style></head><body>\n{body}\n</body></html>\n"
    )
    with open(OUT_HTML, "w", encoding="utf-8", newline="\n") as f:
        f.write(full)
    print("HTML", os.path.getsize(OUT_HTML) // 1024, "KB")


if __name__ == "__main__":
    main()
