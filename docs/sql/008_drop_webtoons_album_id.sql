-- 008_drop_webtoons_album_id.sql
-- 목적: 다대다 전환이 끝난 뒤 webtoons.album_id 컬럼 삭제. API 문서 4장 6번
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
--
-- !! 되돌리기 어려운 변경입니다. 반드시 마지막에, 아래 조건을 모두 만족한 뒤에 실행하세요. !!
--   1. 003번 파일을 실행해서 album_webtoons가 있다.
--   2. Webtoon 엔티티에서 album 필드를 제거한 코드가 배포되어, 더 이상 webtoons.album_id를 쓰지 않는다.
--   3. 사전 확인 결과가 0이다.
--        SELECT count(*) FROM webtoons w
--        WHERE w.album_id IS NOT NULL
--          AND NOT EXISTS (SELECT 1 FROM album_webtoons aw WHERE aw.album_id = w.album_id AND aw.webtoon_id = w.id);

BEGIN;

ALTER TABLE webtoons DROP COLUMN album_id;

COMMIT;

-- 롤백 (데이터는 되돌릴 수 없고 컬럼 구조만 복구):
--   ALTER TABLE webtoons ADD COLUMN album_id bigint REFERENCES albums (id);
