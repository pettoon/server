-- 020_alter_common_codes_option_value_text.sql
-- 목적: common_codes.option_value를 varchar(1000)에서 text로 넓힌다.
--       디자인팀 그림체 프롬프트가 7천자 수준이라 1000자 컬럼에 들어가지 않는다.
--       (OpenAI 이미지 프롬프트 한도는 32000자라 서버 고정 문구를 더해도 여유가 있다)
-- 이 파일은 DDL입니다. 아직 어떤 DB에도 실행하지 않았습니다. (개발 DB에는 사용자 승인 후 실행)
-- 실행 계정: pettoon_dev (common_codes의 소유자)
--
-- 안전성 (PostgreSQL)
--   - varchar(n) -> text 는 테이블을 다시 쓰지 않는 메타데이터 변경이라 바로 끝나고, 기존 값은 그대로 유지됩니다.
--   - 서버를 멈출 필요가 없습니다. 개발서버는 ddl-auto: none이라 컬럼 타입을 검사하지 않습니다.
--   - 이 SQL과 JAR 배포 순서는 상관없습니다. (엔티티는 columnDefinition = "text"로 맞춰 둠)
-- 여러 번 실행해도 결과가 같습니다.

BEGIN;

ALTER TABLE common_codes ALTER COLUMN option_value TYPE text;

COMMIT;

-- 롤백 (저장된 값이 1000자를 넘으면 실패하므로, 긴 값을 넣은 뒤에는 되돌리지 마세요):
--   ALTER TABLE common_codes ALTER COLUMN option_value TYPE varchar(1000);
