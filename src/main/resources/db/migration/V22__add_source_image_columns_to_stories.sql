-- V22: stories에 엔티티가 쓰는 원본 사진 컬럼 두 개를 보장한다.
--
-- 왜 필요한가
--   - source_image_urls: 스토리에 올린 원본 사진(최대 3장). docs/sql/006에 있었지만 개발 DB에 적용되지 않았다.
--     #97(2026-11-16)에서 Story 엔티티가 이 컬럼을 쓰기 시작하면서, 스토리 저장·조회·프로필·피드가
--     `ERROR: column s1_0.source_image_urls does not exist`로 실패했다.
--   - source_images_private: 원본 사진 비공개 여부. #88(2026-11-12)에서 엔티티에 추가됐지만 만드는 SQL이 없었고,
--     개발 DB에는 누군가 직접 만들어 두었다.
--
-- 재실행 안전
--   - 두 문장 모두 IF NOT EXISTS라서, 사람이 먼저 실행했거나 이미 컬럼이 있는 DB에서도 실패하지 않는다.
--     (2026-11-17 개발 DB는 source_image_urls를 직접 실행해 복구했고, 이 파일이 그 이력을 코드로 남긴다.)
--   - 기존 행은 기본값으로 채워진다. source_image_urls는 빈 목록 [], source_images_private는 false.
--
-- 롤백이 필요하면 (컬럼을 쓰는 JAR를 먼저 이전 버전으로 되돌린 뒤. 컬럼을 먼저 지우면 조회가 실패한다):
--   ALTER TABLE stories DROP COLUMN IF EXISTS source_image_urls;
--   ALTER TABLE stories DROP COLUMN IF EXISTS source_images_private;
--   DELETE FROM flyway_schema_history WHERE version = '22';   -- 다시 적용될 수 있게 이력도 지운다

ALTER TABLE stories ADD COLUMN IF NOT EXISTS source_image_urls jsonb NOT NULL DEFAULT '[]';
ALTER TABLE stories ADD COLUMN IF NOT EXISTS source_images_private boolean NOT NULL DEFAULT false;

COMMENT ON COLUMN stories.source_image_urls IS '스토리에 올린 원본 사진의 S3 키 목록(jsonb 배열, 최대 3장). 기본 빈 배열';
COMMENT ON COLUMN stories.source_images_private IS '원본 사진 비공개 여부. true면 다른 사용자에게 원본 사진을 보여주지 않는다. 기본 false';
