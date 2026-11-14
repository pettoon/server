-- V21: 목록 화면용 축소본(썸네일)의 S3 키를 저장한다.
--
-- 커뮤니티 피드·프로필에서 원본(만화 합성 이미지 약 1.4~2.3MB, 프로필 사진 최대 1080px)을 그대로 내려주면
-- 이미지가 늦게 뜬다. 목록 응답은 축소본 주소를 쓰고, 상세 응답은 원본을 쓴다. (docs/S3_이미지_업로드_가이드.md 11장)
--
-- Flyway가 서버(dev 프로파일)를 시작할 때 자동으로 적용한다. 한 파일이 한 트랜잭션이라 실패하면 모두 취소된다.
-- 사람이 먼저 실행해 두었어도 실패하지 않도록 IF NOT EXISTS를 쓴다.
--
-- 설계
--   - 두 컬럼 모두 NULL 허용이다. NULL은 "축소본 없음"이라는 뜻이고, 그때는 목록에도 원본이 나간다.
--     기존 행은 NULL로 시작하며, 서버가 시작된 뒤 백그라운드에서 채운다. (ThumbnailBackfill)
--   - 축소본 파일은 원본과 같은 폴더에 `<원본 이름>-thumb.jpg`로 저장한다.
--       만화: dev/webtoon-result/{userId}/{generationId}/merged-thumb.jpg (가로 720px, JPEG)
--       프로필: pets/{uuid}-thumb.jpg (긴 변 256px, JPEG)
--   - 이미지가 바뀌면(컷 수정 적용, 프로필 사진 변경) 서버가 이전 키를 비우고 새 축소본을 만든다.
--
-- 롤백이 필요하면 (축소본이 들어간 JAR를 먼저 이전 버전으로 되돌린 뒤. 컬럼을 먼저 지우면 조회가 실패한다):
--   ALTER TABLE webtoons DROP COLUMN IF EXISTS thumbnail_key;
--   ALTER TABLE pets DROP COLUMN IF EXISTS profile_thumbnail_key;
--   DELETE FROM flyway_schema_history WHERE version = '21';   -- 다시 적용될 수 있게 이력도 지운다

ALTER TABLE webtoons ADD COLUMN IF NOT EXISTS thumbnail_key text;
ALTER TABLE pets ADD COLUMN IF NOT EXISTS profile_thumbnail_key varchar(500);

COMMENT ON COLUMN webtoons.thumbnail_key IS '목록용 만화 이미지 축소본의 S3 키 (가로 720px JPEG). NULL이면 축소본 없음 → 원본(image_url) 사용';
COMMENT ON COLUMN pets.profile_thumbnail_key IS '목록용 프로필 사진 축소본의 S3 키 (긴 변 256px JPEG). NULL이면 축소본 없음 → 원본(profile_image_key) 사용';
