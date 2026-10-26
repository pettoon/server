-- 002_alter_webtoons_add_tags.sql
-- 목적: 만화 태그 저장 (여러 개 선택). webtoons.tags jsonb 컬럼으로 구현. API 문서 4장 2번
-- 쓰이는 API: C-1, C-2, D-4, F-1, F-3, G-1
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
--
-- !! 적용하지 않습니다 (2026-10-26 결정). !!
--   다른 팀원이 Webtoon 엔티티에 hashtags(jsonb)를 추가했고, 태그는 그 컬럼에 저장합니다. (013번)
--   tags 컬럼을 또 만들면 같은 값을 두 곳에 저장하게 되어 이 파일은 실행하지 않습니다. 기록용으로 남겨 둡니다.
--   (아래의 "필요도: 필수" 설명은 결정 이전 내용입니다)
--
-- 생성·갤러리 범위에서의 필요도: 필수. 기존 컬럼에는 태그를 저장할 곳이 없음 (적용_순서_생성_갤러리.md 1-2장)
--
-- 별도 테이블(webtoon_tags) 대신 webtoons의 jsonb 컬럼으로 정했습니다. 태그 코드를 문자열 배열로 저장합니다.
--   예) ["BEST", "HAPPY"]
--   태그 코드(6개): 최고=BEST, 슬픔=SAD, 화남=ANGRY, 잘못함=MISTAKE, 기쁨=JOY, 행복=HAPPY   (코드 이름은 제안)
--
-- jsonb 컬럼 방식의 특징 (알아 둘 점)
--   - 태그 값 검증(허용된 6개만, 중복 불가)은 DB가 아니라 서버 코드에서 공통코드 WEBTOON_TAG와 비교해서 합니다. 목록이 바뀌어도 DDL을 고치지 않기 위함.
--     (결정: 열거값은 만들지 않고 공통코드로 검증합니다. 공통코드_정리.md 9장 1번)
--   - DB 제약은 "배열인지"만 검사합니다.
--   - 태그로 만화를 찾는 기능이 생기면 `tags @> '["JOY"]'` 조건과 GIN 인덱스가 필요합니다. 지금 화면에는 태그 검색이 없어서 만들지 않았습니다.
--   - 태그 수정은 배열 전체를 교체하는 방식입니다.

BEGIN;

ALTER TABLE webtoons
    ADD COLUMN tags jsonb NOT NULL DEFAULT '[]'::jsonb,
    ADD CONSTRAINT ck_webtoons_tags_array CHECK (jsonb_typeof(tags) = 'array');

COMMENT ON COLUMN webtoons.tags IS '태그 코드 배열(jsonb). 예: ["BEST","HAPPY"]. BEST(최고), SAD(슬픔), ANGRY(화남), MISTAKE(잘못함), JOY(기쁨), HAPPY(행복). 값 검증과 중복 방지는 서버에서 처리';
COMMENT ON CONSTRAINT ck_webtoons_tags_array ON webtoons IS '태그는 JSON 배열이어야 함';

COMMIT;

-- 롤백:
--   ALTER TABLE webtoons DROP CONSTRAINT ck_webtoons_tags_array, DROP COLUMN tags;
