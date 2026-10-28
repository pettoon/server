-- 016_create_stories_user_index.sql
-- 목적: 내 스토리 목록(J-2)과 작성자별 조회용 인덱스. (API 문서 4장의 `stories (user_id, created_at)`)
-- 이 파일은 DDL입니다. 2026-10-28 사용자 승인을 받아 개발 DB에 실행했습니다.
-- 실행 계정: pettoon_dev (README 참고)
--
-- 참고: 지금 코드의 목록 조회(J-2, 피드)는 `created_at`이 아니라 ID 내림차순으로 정렬합니다.
-- 이 인덱스는 `user_id` 조건에는 쓰이지만 정렬까지 돕지는 못합니다. 정렬까지 돕는 `(user_id, id DESC)`는
-- 스토리가 많아졌을 때 필요하면 별도로 추가합니다. (이 파일에는 넣지 않았습니다)

BEGIN;

CREATE INDEX IF NOT EXISTS idx_stories_user_created ON stories (user_id, created_at DESC);

COMMENT ON INDEX idx_stories_user_created IS '작성자별 스토리 목록(최신순) 조회용';

COMMIT;

-- 롤백:
--   DROP INDEX IF EXISTS idx_stories_user_created;
