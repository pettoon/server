-- 004_alter_webtoon_generations.sql
-- 목적: 생성 유형, 수정(부모 생성 건·대상 컷), 기록 날짜, AI 호출 시각, 컷별 이미지. API 문서 4장 3번, 4번, 9번
-- 쓰이는 API: D-1 ~ D-6, E-1
-- 이 파일은 초안이며 아직 어떤 DB에도 실행하지 않았습니다.
--
-- 생성·갤러리 범위에서의 필요도 (기존 컬럼 검토 결과, 적용_순서_생성_갤러리.md 1-2장)
--   필수: kind, parent_id, target_cut 과 관련 제약, uk_wg_one_revision_per_parent
--         (만화 수정 E-1. 기존 컬럼에는 수정 연결·대상 컷·생성 건당 1회 제한을 저장할 곳이 없음)
--   필수: record_date (기록 날짜를 만들기 시작한 날로 고정. 자정 전후에 생성·저장해도 날짜가 바뀌지 않게 생성 건에 저장)
--   권장: ai_requested_at, idx_wg_user_ai_requested
--         (없어도 'AI 호출 직전에 행 생성'으로 created_at 행 수를 세는 우회 가능. 단 호출 전·후 실패 구분 불가)
--   권장: result_cut_image_urls, ck_wg_cut_urls
--         (없어도 컷 파일 경로 규칙 cut-1~3으로 우회 가능. 단 컷 목록이 DB에 남지 않음)
--   권장: idx_wg_user_created (생성 이력 조회 속도)
--
-- 컬럼 설명
--   kind                  : CREATE(처음 생성), REGENERATE(재생성), REVISION(컷 수정). 컬럼 이름이 type이 아닌 이유는 예약어·자바 이름 충돌을 피하기 위함
--   parent_id             : 수정·재생성의 기준이 된 생성 건
--   target_cut            : 수정한 컷 번호(1~3). REVISION일 때만 사용
--   record_date           : 만들기를 시작한 날(한국 시간, 기획서 기준 오늘). D-4 저장 시 웹툰의 기록 날짜로 씀. 클라이언트가 보내지 않음
--   ai_requested_at       : AI API를 실제로 호출한 시각. 이 값이 NULL이 아닌 건만 한도(하루 2회, 월 20회)에 센다
--   result_cut_image_urls : 서버가 3컷 결과를 프레임 기준으로 자른 이미지 3개(jsonb 배열)
--   result_image_url(기존) : AI가 준 3컷 합성 이미지. 목록·썸네일에도 이 합성 이미지를 쓴다

BEGIN;

ALTER TABLE webtoon_generations
    ADD COLUMN kind                  varchar(20)  NOT NULL DEFAULT 'CREATE',
    ADD COLUMN parent_id             bigint,
    ADD COLUMN target_cut            integer,
    ADD COLUMN record_date           date,
    ADD COLUMN ai_requested_at       timestamp(6),
    ADD COLUMN result_cut_image_urls jsonb,
    ADD CONSTRAINT fk_wg_parent FOREIGN KEY (parent_id) REFERENCES webtoon_generations (id),
    ADD CONSTRAINT ck_wg_kind CHECK (kind IN ('CREATE', 'REGENERATE', 'REVISION')),
    ADD CONSTRAINT ck_wg_target_cut CHECK (target_cut IS NULL OR target_cut BETWEEN 1 AND 3),
    ADD CONSTRAINT ck_wg_revision_fields CHECK (kind <> 'REVISION' OR (parent_id IS NOT NULL AND target_cut IS NOT NULL)),
    ADD CONSTRAINT ck_wg_cut_urls CHECK (
        result_cut_image_urls IS NULL
        OR CASE WHEN jsonb_typeof(result_cut_image_urls) = 'array'
                THEN jsonb_array_length(result_cut_image_urls) = 3
                ELSE false END
    );

-- 생성 건당 수정 1회를 DB에서 보장한다.
-- 실패·중단된 수정은 제외한다. (실패한 수정 뒤에 다시 수정할 수 있게 하려는 가정. 5장 확정 필요)
CREATE UNIQUE INDEX uk_wg_one_revision_per_parent
    ON webtoon_generations (parent_id)
    WHERE kind = 'REVISION' AND status NOT IN ('FAILED', 'CANCELED');

-- 하루·월 한도 집계용
CREATE INDEX idx_wg_user_ai_requested
    ON webtoon_generations (user_id, ai_requested_at)
    WHERE ai_requested_at IS NOT NULL;

CREATE INDEX idx_wg_user_created ON webtoon_generations (user_id, created_at);

COMMENT ON COLUMN webtoon_generations.kind                  IS '생성 유형: CREATE(처음 생성), REGENERATE(재생성), REVISION(컷 수정)';
COMMENT ON COLUMN webtoon_generations.parent_id             IS '수정·재생성의 기준이 된 생성 건 (webtoon_generations.id)';
COMMENT ON COLUMN webtoon_generations.target_cut            IS '수정한 컷 번호(1~3). kind가 REVISION일 때만 사용';
COMMENT ON COLUMN webtoon_generations.record_date           IS '기록 날짜. 만들기를 시작한 날(한국 시간). D-4 저장 시 웹툰의 기록 날짜로 씀';
COMMENT ON COLUMN webtoon_generations.ai_requested_at       IS 'AI API를 실제로 호출한 시각. NULL이 아닌 건만 하루 2회·월 20회 한도에 포함';
COMMENT ON COLUMN webtoon_generations.result_cut_image_urls IS '서버가 3컷 결과를 컷 프레임 기준으로 자른 이미지 3개 (jsonb 배열)';
COMMENT ON COLUMN webtoon_generations.result_image_url      IS 'AI가 만든 3컷 합성 이미지 (원본). 목록·썸네일에도 사용';
COMMENT ON CONSTRAINT fk_wg_parent           ON webtoon_generations IS '수정·재생성 기준 생성 건 참조';
COMMENT ON CONSTRAINT ck_wg_kind             ON webtoon_generations IS 'kind는 CREATE, REGENERATE, REVISION 중 하나';
COMMENT ON CONSTRAINT ck_wg_target_cut       ON webtoon_generations IS '수정 대상 컷은 1~3';
COMMENT ON CONSTRAINT ck_wg_revision_fields  ON webtoon_generations IS '컷 수정(REVISION)은 parent_id와 target_cut이 필수';
COMMENT ON CONSTRAINT ck_wg_cut_urls         ON webtoon_generations IS '컷 이미지 목록은 3개짜리 배열';
COMMENT ON INDEX uk_wg_one_revision_per_parent IS '생성 건당 수정 1회 보장 (실패·중단된 수정은 제외)';
COMMENT ON INDEX idx_wg_user_ai_requested      IS '사용자별 AI 호출 횟수(하루·월 한도) 집계용';
COMMENT ON INDEX idx_wg_user_created           IS '사용자별 생성 이력 조회용';

COMMIT;

-- 한도 집계 예시 (시각은 앱이 한국 시간으로 저장한다고 가정. README의 시간대 주의 참고)
--   오늘 사용 횟수: SELECT count(*) FROM webtoon_generations
--                   WHERE user_id = :userId AND ai_requested_at >= date_trunc('day', localtimestamp);
--   이번 달 사용 횟수: SELECT count(*) FROM webtoon_generations
--                   WHERE user_id = :userId AND ai_requested_at >= date_trunc('month', localtimestamp);
-- 실제로는 앱이 경계 시각(오늘 00:00, 이번 달 1일 00:00)을 계산해서 파라미터로 넘기는 편이 시간대 문제가 적다.

-- 롤백:
--   COMMENT ON COLUMN webtoon_generations.result_image_url IS NULL;
--   DROP INDEX idx_wg_user_created;
--   DROP INDEX idx_wg_user_ai_requested;
--   DROP INDEX uk_wg_one_revision_per_parent;
--   ALTER TABLE webtoon_generations
--       DROP CONSTRAINT ck_wg_cut_urls, DROP CONSTRAINT ck_wg_revision_fields,
--       DROP CONSTRAINT ck_wg_target_cut, DROP CONSTRAINT ck_wg_kind, DROP CONSTRAINT fk_wg_parent,
--       DROP COLUMN result_cut_image_urls, DROP COLUMN ai_requested_at,
--       DROP COLUMN target_cut, DROP COLUMN record_date, DROP COLUMN parent_id, DROP COLUMN kind;
