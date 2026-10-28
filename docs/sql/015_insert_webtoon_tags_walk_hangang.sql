-- 015_insert_webtoon_tags_walk_hangang.sql
-- 목적: 만화 해시태그(WEBTOON_TAG)에 디자인의 `#산책`, `#한강`을 추가한다. (2026-10-28 결정)
-- 이 파일은 DML(INSERT)입니다. 2026-10-28 개발 DB에 실행했습니다.
-- 선행 조건: 009, 010번.
--
-- 여러 번 실행해도 안전합니다. (ON CONFLICT DO NOTHING)
-- 서버는 코드(`WALK`)를 저장하고, 조회 응답에 이름(`산책`)을 함께 내려줍니다. (tagNames)

BEGIN;

INSERT INTO common_codes (group_code, code, code_name, description, sort_order, created_at, updated_at) VALUES
    ('WEBTOON_TAG', 'WALK',    '산책', NULL, 7, now(), now()),
    ('WEBTOON_TAG', 'HANGANG', '한강', NULL, 8, now(), now())
ON CONFLICT (group_code, code) DO NOTHING;

COMMIT;

-- 확인:
--   SELECT code, code_name, sort_order FROM common_codes WHERE group_code = 'WEBTOON_TAG' ORDER BY sort_order;
--   -- 기대: 8행 (BEST, SAD, ANGRY, MISTAKE, JOY, HAPPY, WALK, HANGANG)
--
-- 롤백:
--   DELETE FROM common_codes WHERE group_code = 'WEBTOON_TAG' AND code IN ('WALK', 'HANGANG');
--   (이미 만화에 붙은 태그가 있으면 이름이 코드 그대로 보입니다.)
