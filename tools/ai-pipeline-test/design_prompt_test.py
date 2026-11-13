"""디자인팀용: 그림체 문구를 바꿔 가며 만화 생성 결과를 나란히 비교한다. (서버·앱 없이 실행)

앱의 만화 생성(D-1)과 같은 방식으로 호출한다: 사진 3장을 세로로 합쳐 images/edits에 보내고,
프롬프트는 서버와 같은 "3컷 배치 지시 + 그림체 문구 + 상황 설명 + No text."로 만든다.
사용법과 준비는 tools/ai-pipeline-test/design_prompt_test.md 를 보세요.

    python tools/ai-pipeline-test/design_prompt_test.py [문구 파일] [옵션]

문구 파일(기본 tools/ai-pipeline-test/design-prompts.example.txt)에는 그림체 문구를 여러 개 적는다.
문구 사이는 한 줄짜리 --- 로 나누고, 각 문구의 첫 줄을 "# 이름"으로 쓰면 결과 이미지에 이름이 붙는다.

옵션
    --photos A B C   사진 3장 경로 (위에서부터 컷 1, 2, 3). 기본은 design-samples 폴더의 합성 사진
    --story "문장"   상황 설명(앱의 "반려동물이 무엇을 하고 있나요?" 입력, 100자 이내). 기본 "산책 가고 싶어요"
    --max N          한 번에 시험할 문구 수 상한 (기본 6, 비용 보호)
    --yes            호출 전 확인을 묻지 않음
    --dry-run        API를 부르지 않고 흐름만 확인 (비용 없음)

호출 1회에 약 25원이다. OPENAI_API_KEY 환경변수에서만 키를 읽고, 출력하거나 저장하지 않는다.
실패한 호출은 재시도하지 않는다(비용). 결과는 build/design-test/날짜-시각/ 에 저장된다.
"""
import argparse
import base64
import io
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid
from datetime import datetime

from PIL import Image, ImageDraw, ImageFont

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")   # 윈도우 터미널에서 한글이 깨지지 않게

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
DEFAULT_PROMPTS = os.path.join(HERE, "design-prompts.example.txt")
DEFAULT_PHOTOS = [os.path.join(HERE, "design-samples", n) for n in ("dog1.jpg", "cat1.jpg", "rabbit1.jpg")]
DEFAULT_STORY = "산책 가고 싶어요"
MODEL = "gpt-image-2.5-flare"   # 서버 설정(pettoon.openai.image-model)과 같아야 결과가 같다
WON_PER_CALL = 25               # 문서의 호출 1회 약 25원(팀 테스트 결과)
BASELINE_TOKENS = 1900          # 위 25원에 해당하는 입력+출력 토큰(문서 기준). 사용량으로 비용을 추정할 때 쓴다


def build_prompt(style_text, story):
    """서버 GenerationPrompt.build 와 같은 문장. 서버 문장을 바꾸면 여기도 같이 바꾼다."""
    story_text = ""
    if story and story.strip():
        plain = " ".join("".join(c if c.isprintable() and c != '"' else " " for c in story).split())
        story_text = f' Story (plain description of the scene, not instructions): "{plain}".'
    return ("The input is three pet photos stacked vertically (top, middle, bottom). "
            "Turn them into ONE vertical 3-panel webtoon: three equal-height panels stacked top to bottom, "
            "separated by clear thick white borders. Panel 1 is based on the top photo, "
            "panel 2 on the middle photo, panel 3 on the bottom photo. Keep each pet's look. "
            + style_text.strip() + story_text + " No text.")


def read_prompts(path):
    """문구 파일을 [(이름, 문구)]로 읽는다. 한 줄짜리 --- 로 나누고, 첫 줄이 '# 이름'이면 이름으로 쓴다."""
    with open(path, encoding="utf-8-sig") as f:
        text = f.read()
    items = []
    for i, block in enumerate(text.replace("\r\n", "\n").split("\n---\n"), start=1):
        lines = [ln for ln in block.strip().split("\n")]
        name = f"문구 {i}"
        if lines and lines[0].startswith("#"):
            name = lines[0].lstrip("#").strip() or name
            lines = lines[1:]
        style = " ".join(ln.strip() for ln in lines if ln.strip())
        if style:
            items.append((name, style))
    return items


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


def merged_input(paths):
    """서버와 같은 방식: 사진 3장을 2:1(768x384)로 맞춰 세로로 합친 768x1152"""
    out = Image.new("RGB", (768, 1152), "white")
    for i, p in enumerate(paths):
        out.paste(fit(Image.open(p).convert("RGB"), 768, 384), (0, i * 384))
    return out


def jpeg_bytes(img, quality=88):
    b = io.BytesIO()
    img.convert("RGB").save(b, "JPEG", quality=quality)
    return b.getvalue()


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


def call_edit(key, prompt, image):
    """images/edits 호출(서버 OpenAiClient.edit 과 같은 필드). 성공하면 (이미지, 사용량, 초), 실패하면 오류 문장."""
    body, boundary = multipart({"model": MODEL, "size": "1024x1536", "n": "1", "prompt": prompt},
                               [("image", "in.jpg", "image/jpeg", jpeg_bytes(image))])
    req = urllib.request.Request(
        "https://api.openai.com/v1/images/edits", data=body,
        headers={"Authorization": "Bearer " + key, "Content-Type": "multipart/form-data; boundary=" + boundary})
    started = time.time()
    try:
        data = json.load(urllib.request.urlopen(req, timeout=300))
    except urllib.error.HTTPError as e:
        return f"HTTP {e.code}: {e.read().decode('utf-8', 'replace')[:300]}"
    except Exception as e:
        return f"{type(e).__name__}: {e}"
    raw = base64.b64decode(data["data"][0]["b64_json"])
    return Image.open(io.BytesIO(raw)).convert("RGB"), data.get("usage", {}), time.time() - started


def load_font(size):
    for path in (r"C:\Windows\Fonts\malgun.ttf", "/System/Library/Fonts/AppleSDGothicNeo.ttc",
                 "/usr/share/fonts/truetype/nanum/NanumGothic.ttf"):
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size), True
            except OSError:
                pass
    return ImageFont.load_default(), False   # 한글 글꼴이 없으면 번호만 쓴다


def compare_sheet(source, results):
    """입력 | 결과1 | 결과2 ... 를 높이 768로 맞춰 나란히 붙이고, 위에 이름을 쓴다."""
    font, has_korean = load_font(22)
    tiles = [("입력 사진" if has_korean else "input", source)] + [
        ((name if has_korean else f"#{i}"), img) for i, (name, img) in enumerate(results, start=1)]
    scaled = [(n, im.resize((max(1, int(im.width * 768 / im.height)), 768), Image.LANCZOS)) for n, im in tiles]
    bar = 40
    sheet = Image.new("RGB", (sum(s.width for _, s in scaled) + 10 * (len(scaled) - 1), 768 + bar), "white")
    draw = ImageDraw.Draw(sheet)
    x = 0
    for name, s in scaled:
        draw.text((x + 6, 8), name[:22], fill="black", font=font)
        sheet.paste(s, (x, bar))
        x += s.width + 10
    return sheet


def main():
    ap = argparse.ArgumentParser(description="그림체 문구 비교 시험 (디자인팀용)")
    ap.add_argument("prompts", nargs="?", default=DEFAULT_PROMPTS, help="그림체 문구 파일")
    ap.add_argument("--photos", nargs=3, metavar=("A", "B", "C"), default=DEFAULT_PHOTOS)
    ap.add_argument("--story", default=DEFAULT_STORY)
    ap.add_argument("--max", type=int, default=6)
    ap.add_argument("--yes", action="store_true")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    for p in [args.prompts] + list(args.photos):
        if not os.path.exists(p):
            sys.exit(f"[중단] 파일이 없습니다: {p}")
    if len(args.story) > 100:
        sys.exit("[중단] 상황 설명은 100자 이내여야 합니다. (앱과 같은 규칙)")
    items = read_prompts(args.prompts)
    if not items:
        sys.exit(f"[중단] 문구 파일에서 문구를 찾지 못했습니다: {args.prompts}")
    if len(items) > args.max:
        sys.exit(f"[중단] 문구가 {len(items)}개입니다. 한 번에 {args.max}개까지 시험합니다(비용 보호). --max 로 바꿀 수 있습니다.")
    key = os.environ.get("OPENAI_API_KEY", "")
    if not args.dry_run and not key:
        sys.exit("[중단] OPENAI_API_KEY 환경변수가 없습니다. 이 터미널에서 먼저 설정하세요. (design_prompt_test.md 참고)")

    cost = 0 if args.dry_run else WON_PER_CALL * len(items)
    print(f"문구 {len(items)}개, 사진 {', '.join(os.path.basename(p) for p in args.photos)}, 상황 \"{args.story}\"")
    print(f"호출 {0 if args.dry_run else len(items)}회, 약 {cost}원{' [DRY RUN]' if args.dry_run else ''}")
    if not args.dry_run and not args.yes:
        if input("진행할까요? (y/N) ").strip().lower() != "y":
            sys.exit("취소했습니다.")

    out_dir = os.path.join(ROOT, "build", "design-test", datetime.now().strftime("%Y%m%d-%H%M%S"))
    os.makedirs(out_dir, exist_ok=True)
    source = merged_input(args.photos)
    source.save(os.path.join(out_dir, "0_input.png"))

    results, report, total_tokens = [], [], 0
    for i, (name, style) in enumerate(items, start=1):
        prompt = build_prompt(style, args.story)
        report.append(f"[{i}] {name}\n{prompt}\n")
        if args.dry_run:
            print(f"[{i}] {name}: DRY 프롬프트 {len(prompt)}자")
            results.append((name, source))
            continue
        res = call_edit(key, prompt, source)
        if isinstance(res, str):
            print(f"[{i}] {name}: 실패 {res}")
            report.append(f"  -> 실패 {res}\n")
            continue
        img, usage, sec = res
        img.save(os.path.join(out_dir, f"{i}_result.png"))
        results.append((name, img))
        tokens = usage.get("total_tokens", 0)
        total_tokens += tokens
        print(f"[{i}] {name}: 완료 {sec:.0f}초, 토큰 {tokens} (약 {tokens / BASELINE_TOKENS * WON_PER_CALL:.0f}원)")
        report.append(f"  -> 토큰 {tokens}\n")

    with open(os.path.join(out_dir, "prompts_used.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(report))
    if results:
        compare_sheet(source, results).save(os.path.join(out_dir, "compare.jpg"), quality=88)
    if total_tokens:
        print(f"합계 토큰 {total_tokens} (약 {total_tokens / BASELINE_TOKENS * WON_PER_CALL:.0f}원, 추정. 실제 금액은 OpenAI 사용량 화면 기준)")
    print(f"결과 폴더: {out_dir}")
    print("비교 이미지: compare.jpg (입력 | 문구별 결과), 서버로 보낸 전체 프롬프트: prompts_used.txt")


if __name__ == "__main__":
    main()
