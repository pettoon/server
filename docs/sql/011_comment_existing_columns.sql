-- 011_comment_existing_columns.sql
-- 목적: 기존 컬럼 중 코멘트가 없는 컬럼에 코멘트 추가. 대상 테이블: webtoons, webtoon_generations
-- 코멘트 문구는 ERD 논리명을 따른다.
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
--
-- 범위
--   - 002~005, 008에서 새로 만든 컬럼(tags, kind, parent_id 등)은 이미 코멘트가 있어서 제외
--   - webtoons.album_id는 008에서 삭제되므로 제외 (008 실행 전에 이 파일을 실행하면 이 컬럼을 추가해도 됨)
--   - webtoons.image_url, webtoons.record_date(005), webtoon_generations.result_image_url(004)은 이미 코멘트가 있어서 제외
--     (기존 문구가 ERD 논리명과 다름. 아래 "확인 필요" 참고. 2026-10-27 DB 확인: 이 세 컬럼에는 코멘트가 이미 있고, 이 파일이 다루는 나머지 컬럼은 모두 코멘트가 비어 있어 덮어쓰는 값이 없음)
--   - webtoons.title, webtoons.hashtags: 013에서 만든 컬럼인데 DB에는 013의 코멘트가 없어서 이 파일에서 붙임. 다른 테이블(albums, users 등)은 개발 범위 밖이라 제외
--   - 실행 계정: pettoon_dev (두 테이블의 소유자)
--   - created_by, updated_by: ERD에는 없지만 BaseEntity에 매핑되어 있어 DB에 있다고 가정. 없으면 해당 줄에서 오류가 나고 전체가 취소됨
--
-- COMMENT ON은 기존 코멘트를 덮어쓴다. 이미 코멘트가 있는 컬럼이 있는지 먼저 확인한다 (읽기 전용):
--   SELECT c.relname AS table_name, a.attname AS column_name, col_description(a.attrelid, a.attnum) AS comment
--   FROM pg_attribute a
--   JOIN pg_class c ON c.oid = a.attrelid
--   JOIN pg_namespace n ON n.oid = c.relnamespace
--   WHERE n.nspname = 'public'
--     AND c.relname IN ('webtoons', 'webtoon_generations')
--     AND a.attnum > 0 AND NOT a.attisdropped
--   ORDER BY c.relname, a.attnum;
--
-- 확인 필요
--   - webtoon_generations.prompt의 ERD 명칭은 '사진 설명'. API 문서의 prompt(최대 100자)는 사용자 입력 문구라서 명칭이 맞는지 확인 필요

BEGIN;

-- webtoons
COMMENT ON COLUMN webtoons.id            IS '만화 ID';
COMMENT ON COLUMN webtoons.generation_id IS '생성 작업 ID';
COMMENT ON COLUMN webtoons.user_id       IS '회원 ID';
COMMENT ON COLUMN webtoons.content       IS '만화 기록 내용';
COMMENT ON COLUMN webtoons.is_favorite   IS '즐겨찾기 여부';
COMMENT ON COLUMN webtoons.created_at    IS '생성 일시';
COMMENT ON COLUMN webtoons.updated_at    IS '수정 일시';
COMMENT ON COLUMN webtoons.created_by    IS '등록자';
COMMENT ON COLUMN webtoons.updated_by    IS '수정자';
COMMENT ON COLUMN webtoons.title         IS '만화 제목 (최대 200자)';
COMMENT ON COLUMN webtoons.hashtags      IS '해시태그 배열(jsonb). 기본값 []';

-- webtoon_generations
COMMENT ON COLUMN webtoon_generations.id                IS '생성 작업 ID';
COMMENT ON COLUMN webtoon_generations.user_id           IS '회원 ID';
COMMENT ON COLUMN webtoon_generations.pet_id            IS '반려동물 ID';
COMMENT ON COLUMN webtoon_generations.prompt            IS '사진 설명';
COMMENT ON COLUMN webtoon_generations.style             IS '만화 그림체';
COMMENT ON COLUMN webtoon_generations.source_image_urls IS '원본 사진 목록';
COMMENT ON COLUMN webtoon_generations.status            IS '생성 상태';
COMMENT ON COLUMN webtoon_generations.error_message     IS '오류 메시지';
COMMENT ON COLUMN webtoon_generations.created_at        IS '생성 일시';
COMMENT ON COLUMN webtoon_generations.updated_at        IS '수정 일시';
COMMENT ON COLUMN webtoon_generations.created_by        IS '등록자';
COMMENT ON COLUMN webtoon_generations.updated_by        IS '수정자';

COMMIT;

-- 롤백 (코멘트를 비움. 원래 코멘트가 없던 컬럼만 해당. 사전 확인에서 코멘트가 있던 컬럼은 이전 문구로 되돌려야 함):
--   COMMENT ON COLUMN webtoons.id IS NULL;
--   COMMENT ON COLUMN webtoons.generation_id IS NULL;
--   COMMENT ON COLUMN webtoons.user_id IS NULL;
--   COMMENT ON COLUMN webtoons.content IS NULL;
--   COMMENT ON COLUMN webtoons.is_favorite IS NULL;
--   COMMENT ON COLUMN webtoons.created_at IS NULL;
--   COMMENT ON COLUMN webtoons.updated_at IS NULL;
--   COMMENT ON COLUMN webtoons.created_by IS NULL;
--   COMMENT ON COLUMN webtoons.updated_by IS NULL;
--   COMMENT ON COLUMN webtoons.title IS NULL;
--   COMMENT ON COLUMN webtoons.hashtags IS NULL;
--   COMMENT ON COLUMN webtoon_generations.id IS NULL;
--   COMMENT ON COLUMN webtoon_generations.user_id IS NULL;
--   COMMENT ON COLUMN webtoon_generations.pet_id IS NULL;
--   COMMENT ON COLUMN webtoon_generations.prompt IS NULL;
--   COMMENT ON COLUMN webtoon_generations.style IS NULL;
--   COMMENT ON COLUMN webtoon_generations.source_image_urls IS NULL;
--   COMMENT ON COLUMN webtoon_generations.status IS NULL;
--   COMMENT ON COLUMN webtoon_generations.error_message IS NULL;
--   COMMENT ON COLUMN webtoon_generations.created_at IS NULL;
--   COMMENT ON COLUMN webtoon_generations.updated_at IS NULL;
--   COMMENT ON COLUMN webtoon_generations.created_by IS NULL;
--   COMMENT ON COLUMN webtoon_generations.updated_by IS NULL;
