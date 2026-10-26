-- 007_alter_pets_users.sql
-- 목적: 사용자당 반려동물 1마리, 신규 사용자(가입 7일 이내) 조회 인덱스, 사용자 프로필·동의·리프레시 토큰 컬럼. API 문서 4장 7번, 10번, 12번, 13번
-- 쓰이는 API: B-3, B-4, J-1, H-2, 로그인·토큰 재발급
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
-- 2026-10-26 엔티티(User) 기준으로 users 컬럼을 추가했습니다.
--   - 추가: email, introduction(한 줄 소개), age_agreed_at(만 14세 확인), refresh_token_hash, refresh_token_expires_at
--   - neighborhood(내 동네)는 엔티티에서 빠졌지만 컬럼은 지우지 않습니다. (NULL 허용이라 그대로 두어도 동작. 삭제는 기능이 폐기로 확정된 뒤 따로)
--
-- 사전 확인: 한 사용자에 반려동물이 2마리 이상이면 유니크 제약 추가가 실패합니다. (현재 개발 DB는 0건)
--   SELECT user_id, count(*) FROM pets GROUP BY 1 HAVING count(*) > 1;

BEGIN;

-- 사용자당 반려동물 1마리 (user_id 조회 인덱스를 겸함)
ALTER TABLE pets
    ADD CONSTRAINT uk_pets_user UNIQUE (user_id);

-- 프로필·동의·리프레시 토큰 (모두 NULL 허용이라 기존 행에 영향 없음)
ALTER TABLE users
    ADD COLUMN email                    varchar(255),
    ADD COLUMN introduction             varchar(100),
    ADD COLUMN age_agreed_at            timestamp(6),
    ADD COLUMN refresh_token_hash       varchar(255),
    ADD COLUMN refresh_token_expires_at timestamp(6);

-- 탐색 탭의 `신규`(가입 7일 이내) 조회
CREATE INDEX idx_users_created_at ON users (created_at);

COMMENT ON COLUMN users.email                    IS '이메일';
COMMENT ON COLUMN users.introduction             IS '한 줄 소개 (최대 100자)';
COMMENT ON COLUMN users.age_agreed_at            IS '만 14세 이상 확인 일시';
COMMENT ON COLUMN users.refresh_token_hash       IS '리프레시 토큰 해시 (토큰 원문은 저장하지 않음)';
COMMENT ON COLUMN users.refresh_token_expires_at IS '리프레시 토큰 만료 일시';
COMMENT ON CONSTRAINT uk_pets_user ON pets       IS '사용자당 반려동물 1마리';
COMMENT ON INDEX idx_users_created_at            IS '신규 사용자(가입 7일 이내) 조회용';

COMMIT;

-- 롤백:
--   DROP INDEX idx_users_created_at;
--   ALTER TABLE users
--       DROP COLUMN refresh_token_expires_at, DROP COLUMN refresh_token_hash, DROP COLUMN age_agreed_at,
--       DROP COLUMN introduction, DROP COLUMN email;
--   ALTER TABLE pets DROP CONSTRAINT uk_pets_user;
