-- 017_reorder_webtoon_styles.sql
-- 목적: 만화 그림체(WEBTOON_STYLE) 카드 순서를 디자인(W-02)에 맞춘다. (2026-10-28 결정)
--       위에서부터 라인아트, 플랫 컬러, 행동 의인화. 이름·설명은 그대로(서버 값 사용).
-- 이 파일은 DML(UPDATE)입니다. 2026-10-28 개발 DB에 실행했습니다.
-- 여러 번 실행해도 결과가 같습니다.

BEGIN;

UPDATE common_codes SET sort_order = 1, updated_at = now() WHERE group_code = 'WEBTOON_STYLE' AND code = 'LINE_ART';
UPDATE common_codes SET sort_order = 2, updated_at = now() WHERE group_code = 'WEBTOON_STYLE' AND code = 'FLAT_COLOR';
UPDATE common_codes SET sort_order = 3, updated_at = now() WHERE group_code = 'WEBTOON_STYLE' AND code = 'ANTHROPOMORPHIC';

COMMIT;

-- 확인:
--   SELECT code, code_name, sort_order FROM common_codes WHERE group_code = 'WEBTOON_STYLE' ORDER BY sort_order;
--   -- 기대: LINE_ART 1, FLAT_COLOR 2, ANTHROPOMORPHIC 3
--
-- 롤백(010의 원래 순서):
--   UPDATE common_codes SET sort_order = 1 WHERE group_code = 'WEBTOON_STYLE' AND code = 'ANTHROPOMORPHIC';
--   UPDATE common_codes SET sort_order = 2 WHERE group_code = 'WEBTOON_STYLE' AND code = 'LINE_ART';
--   UPDATE common_codes SET sort_order = 3 WHERE group_code = 'WEBTOON_STYLE' AND code = 'FLAT_COLOR';
