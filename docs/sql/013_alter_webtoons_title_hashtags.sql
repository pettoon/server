-- 013_alter_webtoons_title_hashtags.sql
-- 목적: Webtoon 엔티티의 title, hashtags 컬럼. (팀 ERD 변경 반영, 커밋 930852b)
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
-- 실행 계정: pettoon_dev (소유자 일관성. README 참고)
--
-- 2026-10-27 실제 DB: hashtags는 NOT NULL DEFAULT '[]'::jsonb 입니다. (아래 ADD COLUMN은 NULL 허용 초안이라 실제와 다름. 엔티티도 nullable = false, 빈 목록으로 초기화)
-- 태그는 이 hashtags 컬럼에 저장합니다. (2026-10-26 결정. 002번의 webtoons.tags는 만들지 않음)
--   - API 문서는 "감정과 해시태그는 같은 개념(태그)"으로 확정했으므로, 값은 공통코드 WEBTOON_TAG의 코드 배열(예: ["BEST","HAPPY"])로 씁니다.
--   - 값 검증과 중복 제거는 서버에서 합니다. DB 제약은 배열인지만 검사합니다.
--   - 002번의 tags는 NOT NULL이었지만 엔티티의 hashtags는 NULL을 허용합니다. 태그가 없으면 빈 배열이나 NULL 중 하나로 통일하세요.
-- 확인 필요: 팀원이 hashtags에 코드가 아니라 자유 입력 해시태그(예: 산책)를 넣을 계획인지 확인해야 합니다.

BEGIN;

ALTER TABLE webtoons
    ADD COLUMN title    varchar(200),
    ADD COLUMN hashtags jsonb,
    ADD CONSTRAINT ck_webtoons_hashtags_array CHECK (hashtags IS NULL OR jsonb_typeof(hashtags) = 'array');

COMMENT ON COLUMN webtoons.title    IS '만화 제목 (최대 200자)';
COMMENT ON COLUMN webtoons.hashtags IS '태그 코드 배열(jsonb). 예: ["BEST","HAPPY"]. 공통코드 WEBTOON_TAG의 코드. 값 검증과 중복 방지는 서버에서 처리';
COMMENT ON CONSTRAINT ck_webtoons_hashtags_array ON webtoons IS '해시태그는 JSON 배열이어야 함';

COMMIT;

-- 롤백:
--   ALTER TABLE webtoons DROP CONSTRAINT ck_webtoons_hashtags_array, DROP COLUMN hashtags, DROP COLUMN title;
