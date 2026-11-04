-- 019_alter_common_codes_add_option_value.sql
-- 목적: 공통코드에 코드별 부가 값 컬럼(option_value)을 둔다. 뜻은 그룹마다 다르다. (2026-11-05 결정)
--       첫 사용처는 그림체(WEBTOON_STYLE)의 이미지 생성 그림체 문구다. 서버 코드(GenerationPrompt)에 고정했던 문구를 옮긴다.
--       GET /api/common-codes?groups=WEBTOON_STYLE 응답의 optionValue로 앱에 내려주고(S10 1번),
--       만화 생성(D-1)은 testPrompt가 없으면 이 값을 그림체 문구로 쓴다.
--       문구는 2026-11-05 시험(tools/ai-pipeline-test/style_reference_test.py의 C 방식)에서 고른 값이다.
-- 이 파일은 DDL(ADD COLUMN)과 DML(UPDATE)입니다. 2026-11-05 개발 DB에 실행했습니다(사용자 승인).
-- (개발 DB에는 처음에 ai_prompt라는 이름으로 만들었다가 같은 날 option_value로 이름을 바꿨습니다.
--  ALTER TABLE common_codes RENAME COLUMN ai_prompt TO option_value; 다른 DB에는 이 파일만 실행하면 됩니다)
-- 여러 번 실행해도 결과가 같습니다. 이 SQL을 먼저 실행한 뒤 이 컬럼을 읽는 JAR를 배포하세요.
-- (문구를 바꾸려면 아래 UPDATE처럼 option_value만 고치면 되고, 서버 재배포는 필요 없습니다)

BEGIN;

ALTER TABLE common_codes ADD COLUMN IF NOT EXISTS option_value varchar(1000);

COMMENT ON COLUMN common_codes.option_value IS '코드별 부가 값. 그룹마다 뜻이 다름. WEBTOON_STYLE은 이미지 생성 그림체 문구';

UPDATE common_codes
SET option_value = 'Crude scribble doodle style: the world''s most clumsy, wobbly lines, as if drawn with a mouse in MS Paint, '
             || 'looking almost like the pet but not quite, pixel-level amateur drawing on a plain white background, proudly sloppy.',
    updated_at = now()
WHERE group_code = 'WEBTOON_STYLE' AND code = 'LINE_ART';

UPDATE common_codes
SET option_value = 'Naive minimalist flat color illustration: no outlines, no shading, no gradients, no texture. '
             || 'Each animal is simplified into rounded solid-color shapes with tiny dot eyes and a small nose, '
             || 'still recognizable by its fur color and markings. Only a few solid colors, with plain flat color shapes as the background.',
    updated_at = now()
WHERE group_code = 'WEBTOON_STYLE' AND code = 'FLAT_COLOR';

UPDATE common_codes
SET option_value = 'Anthropomorphic style: the pets act like humans doing everyday activities, wearing simple human clothes '
             || 'and using human objects (cups, laptops, books, chairs), sitting and standing like people with expressive faces. '
             || 'Cute, soft semi-realistic rendering with warm soft lighting.',
    updated_at = now()
WHERE group_code = 'WEBTOON_STYLE' AND code = 'ANTHROPOMORPHIC';

COMMIT;

-- 확인:
--   SELECT code, sort_order, length(option_value) AS len, left(option_value, 40) AS head
--   FROM common_codes WHERE group_code = 'WEBTOON_STYLE' ORDER BY sort_order;
--   -- 기대: LINE_ART, FLAT_COLOR, ANTHROPOMORPHIC 모두 len이 NULL이 아님
--
-- 롤백 (이 컬럼을 읽는 JAR가 배포된 뒤에는 컬럼을 지우면 앱이 시작되지 않거나 조회가 실패합니다):
--   ALTER TABLE common_codes DROP COLUMN IF EXISTS option_value;
