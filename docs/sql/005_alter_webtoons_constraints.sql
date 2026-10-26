-- 005_alter_webtoons_constraints.sql
-- 목적: 같은 날 만화 1개 규칙(기록 날짜는 오늘만 가능), 즐겨찾기 조회 인덱스. API 문서 4장 4번, 13번
-- 쓰이는 API: C-1, C-2, D-4, G-1, G-2
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
-- 생성·갤러리 범위에서의 필요도: 권장 (적용_순서_생성_갤러리.md 1-2장)
--   유니크 제약: 서비스에서 조회 후 처리 + 사용자 단위 락으로 우회 가능. 단 동시 요청·버그 시 같은 날 만화가 2개 생길 수 있음
--   즐겨찾기 인덱스: 데이터가 늘었을 때 조회 속도용
--
-- 사전 확인: 중복이 있으면 유니크 제약 추가가 실패합니다. (현재 개발 DB는 0건)
--   SELECT user_id, record_date, count(*) FROM webtoons GROUP BY 1, 2 HAVING count(*) > 1;
--
-- 이 유니크 제약은 만화를 실제로 삭제(하드 삭제)하는 방식을 전제로 합니다.
-- 소프트 삭제(deleted_at)를 도입하면 조건부 유니크 인덱스(WHERE deleted_at IS NULL)로 바꿔야 합니다.

BEGIN;

-- 같은 사용자는 같은 날짜에 만화를 1개만 가진다. (캘린더 조회 인덱스를 겸함)
ALTER TABLE webtoons
    ADD CONSTRAINT uk_webtoons_user_record_date UNIQUE (user_id, record_date);

-- 갤러리의 즐겨찾기 목록·개수
CREATE INDEX idx_webtoons_user_favorite ON webtoons (user_id, is_favorite);

COMMENT ON CONSTRAINT uk_webtoons_user_record_date ON webtoons IS '같은 사용자는 같은 날짜에 만화를 1개만 가질 수 있음 (캘린더 조회 인덱스 겸용)';
COMMENT ON INDEX idx_webtoons_user_favorite IS '갤러리 즐겨찾기 목록·개수 조회용';
COMMENT ON COLUMN webtoons.image_url   IS '3컷 합성 이미지 (목록·썸네일). 컷을 수정하면 서버가 다시 합성해서 교체';
COMMENT ON COLUMN webtoons.record_date IS '기록 날짜. 서버 기준 오늘(한국 시간)이며 과거 날짜는 불가';

COMMIT;

-- 롤백:
--   COMMENT ON COLUMN webtoons.image_url IS NULL;
--   COMMENT ON COLUMN webtoons.record_date IS NULL;
--   DROP INDEX idx_webtoons_user_favorite;
--   ALTER TABLE webtoons DROP CONSTRAINT uk_webtoons_user_record_date;
