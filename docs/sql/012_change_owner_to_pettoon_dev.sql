-- 012_change_owner_to_pettoon_dev.sql
-- 목적: pettoon_admin이 만든 테이블 3개의 소유자를 앱 계정 pettoon_dev로 바꾼다.
--       소유자가 아니면 pettoon_dev는 SELECT·INSERT도 할 수 없어서 앨범 API(G-1~G-6)와 공통코드 조회(L-1)가 permission denied로 실패한다.
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
-- 2026-10-27 확인: common_code_groups, common_codes는 이미 pettoon_dev 소유이고, album_webtoons만 pettoon_admin 소유입니다.
--   (pettoon_dev의 SELECT 권한 없음) 필요한 것은 아래 첫 줄(album_webtoons)뿐이고, 나머지 두 줄은 이미 소유자라 바뀌는 것이 없습니다.
--
-- 실행 계정: 이 테이블들의 현재 소유자(pettoon_admin) 또는 RDS 마스터 계정.
--   ALTER TABLE ... OWNER TO 는 실행하는 계정이 새 소유자(pettoon_dev)의 멤버여야 합니다.
--   "must be member of role pettoon_dev" 오류가 나면 마스터 계정으로 다음을 먼저 실행하세요. (실행 후 REVOKE로 되돌릴 수 있음)
--     GRANT pettoon_dev TO pettoon_admin;
--
-- IDENTITY(자동 증가 ID) 시퀀스는 테이블 소유자가 바뀔 때 함께 바뀌므로 따로 바꾸지 않아도 됩니다.
-- 테이블에 이미 있는 데이터, 제약, 코멘트는 그대로 유지됩니다.

BEGIN;

ALTER TABLE album_webtoons      OWNER TO pettoon_dev;
ALTER TABLE common_code_groups  OWNER TO pettoon_dev;
ALTER TABLE common_codes        OWNER TO pettoon_dev;

COMMIT;

-- 실행 후 확인 (읽기 전용). 기대값: 11개 테이블이 모두 pettoon_dev
--   SELECT tablename, tableowner FROM pg_tables WHERE schemaname = 'public' ORDER BY 1;
--   SELECT c.relname, pg_get_userbyid(c.relowner) AS owner FROM pg_class c
--    WHERE c.relkind = 'S' AND c.relnamespace = 'public'::regnamespace ORDER BY 1;   -- 시퀀스 소유자도 pettoon_dev
--   SELECT has_table_privilege('pettoon_dev', 'common_codes', 'SELECT');             -- t
--
-- 롤백(원래 소유자로 되돌리기):
--   ALTER TABLE album_webtoons OWNER TO pettoon_admin;
--   ALTER TABLE common_code_groups OWNER TO pettoon_admin;
--   ALTER TABLE common_codes OWNER TO pettoon_admin;
--
-- 참고: pettoon_rw(팀원 조회용)에 권한이 필요하면 소유자 변경 뒤에 pettoon_dev로 GRANT 하세요.
--   GRANT SELECT ON album_webtoons, common_code_groups, common_codes TO pettoon_rw;
-- 앞으로 새 테이블은 처음부터 pettoon_dev 계정으로 만들면 이 작업이 필요 없습니다.
