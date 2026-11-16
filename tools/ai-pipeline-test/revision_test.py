"""컷 하나만 다시 만들 때(E-1) 그림체가 나머지 컷과 이어지는지 시험한다. (파이프라인 문서 남은 결정 #12)

사용법 (OPENAI_API_KEY가 설정된 터미널에서, 프로젝트 폴더에서):
    python tools/ai-pipeline-test/revision_test.py [완성된 3컷 이미지 경로]

기본 입력은 로컬 시험에서 만든 build/storage/dev/webtoon-result/2/6/merged.png 와 합성 사진(강아지·고양이·토끼).
기본으로 가운데 컷(고양이)을 새 장면으로 다시 만든다.

방식 (환경변수 REVISION_VARIANTS, 기본 "A,C")
    A  컷의 원본 사진 1장과 프롬프트로 한 컷만 새로 만들어 끼워 넣는다. (문서에 제안한 방식, 맥락 없음)
    B  완성된 3컷 이미지와 원본 사진을 함께 보내 "가운데 컷만 다시 그려라"고 한다.
    C  완성된 3컷 이미지에서 고칠 컷만 마스크로 지정해 그 부분만 다시 그린다. (나머지 컷은 그대로 둔다)
    호출 1회에 약 25원이다. 기본(A,C)은 2회, 약 50원.

환경변수: REVISION_CUT(1~3, 기본 2), REVISION_SCENE(새 장면 설명, 영어 권장), REVISION_DRY_RUN=1 (API를 부르지 않고 흐름만 확인)

결과: build/e2e-revision/ 에 방식별 결과와 비교 이미지(compare.jpg, panels.jpg)가 저장된다.
키는 환경변수로만 읽고 출력하거나 저장하지 않는다.
"""
import base64
import io
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid

from PIL import Image, ImageStat

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "build", "e2e-revision")
SAMPLES = os.path.join(ROOT, "docs", "ai-test-images", "samples")
DEFAULT_ORIGINAL = os.path.join(ROOT, "build", "storage", "dev", "webtoon-result", "2", "6", "merged.png")
SOURCES = ["dog1.png", "cat1.png", "rabbit1.png"]   # 컷 1, 2, 3의 원본 사진 (만들 때 올린 순서)
STYLE = "Free-flowing simple line art style, minimal colors."   # 로컬 시험(LINE_ART)과 같은 문구

DRY = os.environ.get("REVISION_DRY_RUN") == "1"
KEY = os.environ.get("OPENAI_API_KEY", "")
CUT = int(os.environ.get("REVISION_CUT", "2"))
SCENE = os.environ.get("REVISION_SCENE", "The pet looks out of the window with curious eyes.")
VARIANTS = [v.strip().upper() for v in os.environ.get("REVISION_VARIANTS", "A,C").split(",") if v.strip()]
POSITION = {1: "top", 2: "middle", 3: "bottom"}[CUT]


def find_bands(img):
    """흰 가로 띠 구간 [(시작행, 끝행)]. 서버의 ImageProcessor와 같은 기준(평균 240 초과, 편차 12 미만, 위아래 10% 제외)."""
    w, h = img.size
    img = img.convert("RGB")
    white = []
    for y in range(h):
        st = ImageStat.Stat(img.crop((0, y, w, y + 1)))
        white.append(min(st.mean) > 240 and max(st.stddev) < 12)
    runs, start = [], None
    for y, v in enumerate(white):
        if v and start is None:
            start = y
        if not v and start is not None:
            runs.append((start, y - 1))
            start = None
    if start is not None:
        runs.append((start, h - 1))
    return [r for r in runs if r[0] > h * 0.1 and r[1] < h * 0.9]


def panel_ranges(img):
    """컷 3개의 [시작행, 끝행) 목록과 띠 기준으로 잘랐는지"""
    w, h = img.size
    bands = find_bands(img)
    if len(bands) == 2:
        ranges = [(0, bands[0][0]), (bands[0][1] + 1, bands[1][0]), (bands[1][1] + 1, h)]
        if all(b - a >= h * 0.1 for a, b in ranges):
            return ranges, True
    t = h // 3
    return [(0, t), (t, 2 * t), (2 * t, h)], False


def png_bytes(img):
    b = io.BytesIO()
    img.save(b, "PNG")
    return b.getvalue()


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


def call_edit(label, fields, files):
    """images/edits 호출. 성공하면 (PNG 이미지, 사용량, 초). 실패하면 None. 비용이 나가므로 재시도하지 않는다."""
    body, boundary = multipart(fields, files)
    req = urllib.request.Request(
        "https://api.openai.com/v1/images/edits", data=body,
        headers={"Authorization": "Bearer " + KEY, "Content-Type": "multipart/form-data; boundary=" + boundary})
    started = time.time()
    try:
        data = json.load(urllib.request.urlopen(req, timeout=300))
    except urllib.error.HTTPError as e:
        print(f"[{label}] 실패 HTTP {e.code}: {e.read().decode('utf-8', 'replace')[:300]}")
        return None
    except Exception as e:  # 제한 시간 등
        print(f"[{label}] 실패 {type(e).__name__}: {e}")
        return None
    raw = base64.b64decode(data["data"][0]["b64_json"])
    return Image.open(io.BytesIO(raw)).convert("RGB"), data.get("usage", {}), time.time() - started


def fit_to_panel(img, width, height):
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


def paste_panel(original, ranges, panel):
    out = original.copy()
    a, b = ranges[CUT - 1]
    out.paste(fit_to_panel(panel, original.width, b - a), (0, a))
    return out


def main():
    original_path = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_ORIGINAL
    if not os.path.exists(original_path):
        sys.exit(f"[중단] 완성된 3컷 이미지가 없습니다: {original_path}")
    if not DRY and not KEY:
        sys.exit("[중단] OPENAI_API_KEY 환경변수가 없습니다. 이 터미널에서 먼저 설정하세요.")
    os.makedirs(OUT, exist_ok=True)
    prefix = "dry_" if DRY else ""

    original = Image.open(original_path).convert("RGB")
    ranges, by_bands = panel_ranges(original)
    a, b = ranges[CUT - 1]
    source = Image.open(os.path.join(SAMPLES, SOURCES[CUT - 1])).convert("RGB").resize((768, 768))
    print(f"입력 {original_path} {original.size}, 컷 {CUT}({POSITION}) 행 {a}~{b}, 띠 기준={by_bands}")
    print(f"방식 {VARIANTS}, 호출 {0 if DRY else len(VARIANTS)}회 (약 {0 if DRY else 25 * len(VARIANTS)}원){' [DRY RUN]' if DRY else ''}")
    original.save(os.path.join(OUT, prefix + "0_original.png"))

    results = {}   # 방식 -> 합성한 3컷 이미지
    panels = {}    # 방식 -> 새 컷 이미지

    if "A" in VARIANTS:
        prompt = ("Turn this pet photo into ONE wide webtoon panel with a thin dark frame border. "
                  f"{STYLE} Scene: {SCENE} No text.")
        if DRY:
            res = (source.resize((1536, 1024)), {}, 0.0)
        else:
            res = call_edit("A", {"model": "gpt-image-2.5-flare", "size": "1536x1024", "n": "1", "prompt": prompt},
                            [("image", "photo.jpg", "image/jpeg", jpeg_bytes(source))])
        if res:
            panels["A"] = res[0]
            results["A"] = paste_panel(original, ranges, res[0])
            print(f"[A] 완료 {res[2]:.0f}초 사용량 {res[1]}")

    if "B" in VARIANTS:
        prompt = (f"The first image is a finished 3-panel vertical webtoon; the second image is the photo of the pet in the {POSITION} panel. "
                  f"Redraw ONLY the {POSITION} panel with a new scene: {SCENE} Keep the other two panels exactly as they are, "
                  "and keep exactly the same art style, colors, line weight and border style. No text.")
        if DRY:
            res = (original.copy(), {}, 0.0)
        else:
            res = call_edit("B", {"model": "gpt-image-2.5-flare", "size": "1024x1536", "n": "1", "prompt": prompt},
                            [("image[]", "webtoon.png", "image/png", png_bytes(original)),
                             ("image[]", "photo.jpg", "image/jpeg", jpeg_bytes(source))])
        if res:
            out_ranges, out_bands = panel_ranges(res[0])
            oa, ob = out_ranges[CUT - 1]
            panels["B"] = res[0].crop((0, oa, res[0].width, ob))
            results["B"] = paste_panel(original, ranges, panels["B"])
            print(f"[B] 완료 {res[2]:.0f}초 사용량 {res[1]} 결과 이미지 띠 기준={out_bands}")

    if "C" in VARIANTS:
        # 고칠 컷만 투명(알파 0)으로 두면 그 부분만 다시 그린다.
        mask = Image.new("RGBA", original.size, (0, 0, 0, 255))
        mask.paste((0, 0, 0, 0), (0, a, original.width, b))
        mask.save(os.path.join(OUT, prefix + "0_mask.png"))
        prompt = (f"This is a 3-panel vertical webtoon. Redraw ONLY the transparent {POSITION} panel with a new scene: {SCENE} "
                  "The pet is the same animal as in that panel. Keep exactly the same art style, colors, line weight and "
                  "border style as the other two panels, and do not change them. No text.")
        if DRY:
            res = (original.copy(), {}, 0.0)
        else:
            res = call_edit("C", {"model": "gpt-image-2.5-flare", "size": "1024x1536", "n": "1", "prompt": prompt},
                            [("image", "webtoon.png", "image/png", png_bytes(original)),
                             ("mask", "mask.png", "image/png", png_bytes(mask))])
        if res:
            out = res[0]
            if out.size != original.size:
                out = out.resize(original.size, Image.LANCZOS)
            panels["C"] = out.crop((0, a, out.width, b))
            results["C"] = paste_panel(original, ranges, panels["C"])
            # 마스크 밖(다른 컷)이 얼마나 그대로인지: 평균 절대 차이(0이면 완전히 같음)
            others = [r for i, r in enumerate(ranges) if i != CUT - 1]
            diff = 0.0
            for ra, rb in others:
                d = ImageStat.Stat(Image.eval(ImageChops_difference(original.crop((0, ra, original.width, rb)),
                                                                     out.crop((0, ra, out.width, rb))), lambda v: v)).mean
                diff += sum(d) / 3 / len(others)
            print(f"[C] 완료 {res[2]:.0f}초 사용량 {res[1]} 마스크 밖 컷의 평균 변화 {diff:.1f}/255")

    for name, image in results.items():
        image.save(os.path.join(OUT, f"{prefix}1_{name}_result.png"))
        panels[name].save(os.path.join(OUT, f"{prefix}1_{name}_panel.png"))

    # 비교 이미지: 전체(원본, 방식들) / 고친 컷만 위아래로
    names = ["원본"] + list(results)
    fulls = [original] + [results[n] for n in results]
    col_w = 440
    sheet = Image.new("RGB", (col_w * len(fulls), int(original.height * col_w / original.width)), "white")
    for i, img in enumerate(fulls):
        sheet.paste(img.resize((col_w, int(img.height * col_w / img.width)), Image.LANCZOS), (i * col_w, 0))
    sheet.save(os.path.join(OUT, prefix + "compare.jpg"), quality=90)

    crops = [original.crop((0, a, original.width, b))] + [fit_to_panel(panels[n], original.width, b - a) for n in results]
    strip = Image.new("RGB", (original.width, (b - a) * len(crops) + 8 * (len(crops) - 1)), "white")
    y = 0
    for crop in crops:
        strip.paste(crop, (0, y))
        y += crop.height + 8
    strip.save(os.path.join(OUT, prefix + "panels.jpg"), quality=90)
    print(f"저장: {OUT}  (순서: {', '.join(names)})")
    print(f"  {prefix}compare.jpg  전체 비교 (왼쪽부터 {', '.join(names)})")
    print(f"  {prefix}panels.jpg   고친 컷만 위아래로 비교 (위에서부터 {', '.join(names)})")


def ImageChops_difference(x, y):
    from PIL import ImageChops
    return ImageChops.difference(x, y)


if __name__ == "__main__":
    main()
