-- 018_alter_albums_add_cover_webtoon.sql
-- 목적: 앨범 표지(커버)로 지정한 만화를 저장. API G-4 `PATCH /albums/{id}`의 `coverWebtoonId`
-- 이 파일은 DDL입니다. 아직 어떤 DB에도 실행하지 않았습니다. (개발 DB에는 사용자 승인 후 실행)
-- 실행 계정: pettoon_dev (albums의 소유자)
--
-- 순서: 이 SQL을 먼저 실행한 뒤에 `coverWebtoonId`가 들어간 JAR를 배포하세요.
--   (엔티티에 새 컬럼이 들어가므로 컬럼이 없는 DB에서는 앨범 API가 모두 500이 됩니다)
--
-- 설계
--   - 표지는 "앨범에 담긴 만화 1개"를 가리키는 `cover_webtoon_id`로 저장합니다. (이미지 주소를 복사하지 않음)
--   - 만화가 삭제되면 표지만 비우고(`ON DELETE SET NULL`) 앨범은 남깁니다. 표지가 비면 가장 최근 만화를 보여 줍니다.
--   - 만화가 앨범에서 빠지는 경우(PUT /albums/{id}/webtoons)의 표지 비우기는 앱 서버가 처리합니다.
--     (album_webtoons 행이 사라져도 이 컬럼은 DB가 알아서 비우지 못합니다)
--   - "표지가 앨범에 담긴 만화인지" 검사는 서버 코드에서 합니다. 기존 `cover_image_url`은 그대로 두고
--     우선순위는 cover_webtoon_id > cover_image_url > 가장 최근 만화 입니다.

BEGIN;

ALTER TABLE albums
    ADD COLUMN cover_webtoon_id bigint REFERENCES webtoons (id) ON DELETE SET NULL;

COMMENT ON COLUMN albums.cover_webtoon_id IS '앨범 표지로 지정한 만화 (webtoons.id). 비어 있으면 담긴 만화 중 가장 최근 만화. 만화가 삭제되면 비워짐';

COMMIT;

-- 롤백:
--   ALTER TABLE albums DROP COLUMN cover_webtoon_id;
