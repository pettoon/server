"""생성 결과 이미지를 서버처럼 3컷으로 자르고, 각 컷 가장자리에 남는 검은 테두리 선을 잰다. (API 호출 없음, 비용 없음)

서버 ImageProcessor.splitPanels 와 같은 규칙으로 자른다: 위·아래 10%를 뺀 구간에서 "흰 줄"(채널 평균의 최솟값 > 240,
채널 표준편차의 최댓값 < 12)이 이어진 띠 2개를 찾아, 띠 사이를 컷으로 삼는다. 띠를 못 찾으면 3등분.

    python tools/ai-pipeline-test/edge_line_check.py 결과1.png 결과2.png ...
    python tools/ai-pipeline-test/edge_line_check.py build/design-test/날짜-시각     (폴더면 *_result.png 모두)

컷마다 위·아래 가장자리 EDGE행(기본 30) 안에서 "검은 픽셀(밝기 < 80)이 가로폭의 절반 이상인 줄"을 찾아
가장자리에서 몇 번째 줄부터 몇 px 두께인지 알려 준다. 가장자리 8행 안에서 시작하면 "얇은 검은 줄"로 보이는 것이다(문제).
"""
import glob
import os
import sys

import numpy as np
from PIL import Image

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")

EDGE = 30            # 가장자리에서 살펴볼 행 수
NEAR = 8             # 이 안에서 시작하는 검은 줄을 "문제"로 본다
DARK = 80            # 이 밝기 미만이면 검은 픽셀
LINE_FRACTION = 0.5  # 한 줄에서 검은 픽셀이 이 비율 이상이면 가로선


def find_cuts(img):
    a = np.asarray(img.convert("RGB"), dtype=np.float32)
    h = a.shape[0]
    mean_min = a.mean(axis=1).min(axis=1)       # 줄마다 채널 평균의 최솟값
    std_max = a.std(axis=1).max(axis=1)         # 줄마다 채널 표준편차의 최댓값
    white = (mean_min > 240) & (std_max < 12)
    lo, hi = int(h * 0.10), int(h * 0.90)
    bands, start = [], None
    for y in range(lo, hi):
        if white[y] and start is None:
            start = y
        elif not white[y] and start is not None:
            bands.append((start, y))
            start = None
    if start is not None:
        bands.append((start, hi))
    if len(bands) == 2:   # 서버도 띠가 정확히 2개일 때만 띠 기준으로 자르고, 아니면 3등분한다.
        return [(0, bands[0][0]), (bands[0][1], bands[1][0]), (bands[1][1], h)], True
    return [(0, h // 3), (h // 3, 2 * h // 3), (2 * h // 3, h)], False


def edge_lines(cut, from_top):
    """가장자리부터 안쪽으로 EDGE행 안의 검은 가로선들을 (시작 행, 두께, 검은 비율)로 돌려준다."""
    gray = np.asarray(cut.convert("L"), dtype=np.float32)
    rows = gray[:EDGE] if from_top else gray[::-1][:EDGE]
    frac = (rows < DARK).mean(axis=1)
    lines, y = [], 0
    while y < len(frac):
        if frac[y] >= LINE_FRACTION:
            s = y
            while y < len(frac) and frac[y] >= LINE_FRACTION:
                y += 1
            lines.append((s, y - s, float(frac[s:y].max())))
        else:
            y += 1
    return lines


def check(path):
    img = Image.open(path).convert("RGB")
    cuts, found = find_cuts(img)
    print(f"\n{os.path.basename(path)}  {img.width}x{img.height}  흰 띠 {'찾음' if found else '못 찾음(3등분)'}")
    problems = 0
    for i, (y0, y1) in enumerate(cuts, start=1):
        cut = img.crop((0, y0, img.width, y1))
        for label, from_top in (("위", True), ("아래", False)):
            lines = edge_lines(cut, from_top)
            near = [l for l in lines if l[0] < NEAR]
            problems += bool(near)
            text = ", ".join(f"{s}행째부터 {t}px" + ("  <-- 문제" if s < NEAR else "") for s, t, _ in lines) or "없음"
            print(f"  컷{i} {label}: {text}")
    print(f"  => 가장자리 검은 줄 {problems}곳" + ("  (깨끗함)" if not problems else ""))
    return problems


def main():
    paths = []
    for arg in sys.argv[1:]:
        paths += sorted(glob.glob(os.path.join(arg, "*_result.png"))) if os.path.isdir(arg) else [arg]
    if not paths:
        sys.exit(__doc__)
    total = sum(check(p) for p in paths)
    print(f"\n합계: 이미지 {len(paths)}장, 가장자리 검은 줄 {total}곳")


if __name__ == "__main__":
    main()
