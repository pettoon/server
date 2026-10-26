-- 010_insert_common_codes.sql
-- 목적: 공통코드 초기 데이터 (7개 그룹, 33개 코드). docs/공통코드_정리.md
-- 이 파일은 DML(INSERT)이며, 초안이고 아직 어떤 DB에도 실행하지 않았습니다.
-- 선행 조건: 009번 파일을 먼저 실행해야 합니다.
--
-- 여러 번 실행해도 안전합니다. 이미 있는 그룹·코드는 건너뜁니다. (ON CONFLICT DO NOTHING)
-- 이미 있는 코드의 표시명을 바꾸려면 이 파일이 아니라 UPDATE로 바꿉니다. (docs/공통코드_정리.md 참고)
--
-- 확인이 필요한 값
--   - PET_BREED_DOG 중 웰시코기, 골든 리트리버, 사모예드는 품종 선택 시트(465:8694)에는 없고 다른 화면에만 나옵니다.
--     웰시코기: 마이페이지(465:10850), 내 정보 수정(465:11249) / 골든 리트리버, 사모예드: 커뮤니티 탐색(465:10219)
--   - PET_SPECIES의 OTHER는 온보딩 화면에서는 "해당 없음", 수정 화면에서는 "기타"로 표시됩니다. 표시명은 우선 "기타"로 넣었습니다.

BEGIN;

-- 그룹 -----------------------------------------------------------------------------
INSERT INTO common_code_groups (group_code, group_name, description, created_at, updated_at) VALUES
    ('PET_SPECIES',      '반려동물 종류',   'pets.species. 반려동물 등록·수정의 종류 선택',            now(), now()),
    ('PET_GENDER',       '반려동물 성별',   'pets.gender. 반려동물 등록·수정의 성별 선택',             now(), now()),
    ('PET_BREED_DOG',    '강아지 품종',     'pets.breed. 종류가 강아지일 때의 품종 선택',              now(), now()),
    ('PET_BREED_CAT',    '고양이 품종',     'pets.breed. 종류가 고양이일 때의 품종 선택',              now(), now()),
    ('WEBTOON_STYLE',    '만화 그림체',     'webtoon_generations.style. 만화 만들기의 그림체 선택',    now(), now()),
    ('WEBTOON_TAG',      '만화 태그',       'webtoons.tags. 일기 저장의 태그 선택 (여러 개 선택)',     now(), now()),
    ('STORY_VISIBILITY', '스토리 공개 범위', 'stories.visibility. 스토리 작성의 공개 범위 선택',        now(), now())
ON CONFLICT (group_code) DO NOTHING;

-- 코드 -----------------------------------------------------------------------------
INSERT INTO common_codes (group_code, code, code_name, description, sort_order, created_at, updated_at) VALUES
    -- 반려동물 종류
    ('PET_SPECIES', 'DOG',   '강아지', NULL,                                        1, now(), now()),
    ('PET_SPECIES', 'CAT',   '고양이', NULL,                                        2, now(), now()),
    ('PET_SPECIES', 'OTHER', '기타',   '온보딩 화면에서는 "해당 없음"으로 표시',    99, now(), now()),

    -- 반려동물 성별 (화면 순서: 여자, 남자)
    ('PET_GENDER', 'FEMALE', '여자', NULL, 1, now(), now()),
    ('PET_GENDER', 'MALE',   '남자', NULL, 2, now(), now()),

    -- 강아지 품종
    ('PET_BREED_DOG', 'MALTESE',          '말티즈',        NULL,                                         1, now(), now()),
    ('PET_BREED_DOG', 'POODLE',           '푸들',          NULL,                                         2, now(), now()),
    ('PET_BREED_DOG', 'POMERANIAN',       '포메라니안',    NULL,                                         3, now(), now()),
    ('PET_BREED_DOG', 'BICHON_FRISE',     '비숑 프리제',   NULL,                                         4, now(), now()),
    ('PET_BREED_DOG', 'SHIH_TZU',         '시츄',          NULL,                                         5, now(), now()),
    ('PET_BREED_DOG', 'WELSH_CORGI',      '웰시코기',      '품종 선택 시트에는 없고 다른 화면에서 확인. 디자인 확인 필요', 6, now(), now()),
    ('PET_BREED_DOG', 'GOLDEN_RETRIEVER', '골든 리트리버', '품종 선택 시트에는 없고 다른 화면에서 확인. 디자인 확인 필요', 7, now(), now()),
    ('PET_BREED_DOG', 'SAMOYED',          '사모예드',      '품종 선택 시트에는 없고 다른 화면에서 확인. 디자인 확인 필요', 8, now(), now()),
    ('PET_BREED_DOG', 'MIXED',            '믹스',          NULL,                                         98, now(), now()),
    ('PET_BREED_DOG', 'OTHER',            '기타',          NULL,                                         99, now(), now()),

    -- 고양이 품종
    ('PET_BREED_CAT', 'KOREAN_SHORTHAIR', '코리안 숏헤어', NULL, 1, now(), now()),
    ('PET_BREED_CAT', 'RUSSIAN_BLUE',     '러시안 블루',   NULL, 2, now(), now()),
    ('PET_BREED_CAT', 'PERSIAN',          '페르시안',      NULL, 3, now(), now()),
    ('PET_BREED_CAT', 'SCOTTISH_FOLD',    '스코티시 폴드', NULL, 4, now(), now()),
    ('PET_BREED_CAT', 'SIAMESE',          '샴',            NULL, 5, now(), now()),
    ('PET_BREED_CAT', 'MIXED',            '믹스',          NULL, 98, now(), now()),
    ('PET_BREED_CAT', 'OTHER',            '기타',          NULL, 99, now(), now()),

    -- 만화 그림체
    ('WEBTOON_STYLE', 'ANTHROPOMORPHIC', '행동 의인화', '행동과 상황에 사람의 일상을 반영', 1, now(), now()),
    ('WEBTOON_STYLE', 'LINE_ART',        '라인아트',    '자유로운 선으로 담은 소박한 일상', 2, now(), now()),
    ('WEBTOON_STYLE', 'FLAT_COLOR',      '플랫 컬러',   '단순한 형태와 색의 조합',         3, now(), now()),

    -- 만화 태그
    ('WEBTOON_TAG', 'BEST',    '최고',   NULL, 1, now(), now()),
    ('WEBTOON_TAG', 'SAD',     '슬픔',   NULL, 2, now(), now()),
    ('WEBTOON_TAG', 'ANGRY',   '화남',   NULL, 3, now(), now()),
    ('WEBTOON_TAG', 'MISTAKE', '잘못함', NULL, 4, now(), now()),
    ('WEBTOON_TAG', 'JOY',     '기쁨',   NULL, 5, now(), now()),
    ('WEBTOON_TAG', 'HAPPY',   '행복',   '디자인에 `행복`과 `행복함`이 섞여 있음. 같은 태그로 처리', 6, now(), now()),

    -- 스토리 공개 범위
    ('STORY_VISIBILITY', 'PUBLIC',  '전체 공개', '모든 사용자가 볼 수 있어요.',            1, now(), now()),
    ('STORY_VISIBILITY', 'FRIENDS', '친구 공개', '나를 팔로우하는 친구만 볼 수 있어요.',   2, now(), now())
ON CONFLICT (group_code, code) DO NOTHING;

COMMIT;

-- 실행 후 확인 (읽기 전용). 기대값: 7개 그룹, 코드 33개
--   SELECT group_code, count(*) AS codes FROM common_codes GROUP BY group_code ORDER BY group_code;
--     PET_BREED_CAT 7 / PET_BREED_DOG 10 / PET_GENDER 2 / PET_SPECIES 3 / STORY_VISIBILITY 2 / WEBTOON_STYLE 3 / WEBTOON_TAG 6
--   SELECT count(*) FROM common_code_groups;   -- 7

-- 롤백:
--   DELETE FROM common_codes
--    WHERE group_code IN ('PET_SPECIES', 'PET_GENDER', 'PET_BREED_DOG', 'PET_BREED_CAT', 'WEBTOON_STYLE', 'WEBTOON_TAG', 'STORY_VISIBILITY');
--   DELETE FROM common_code_groups
--    WHERE group_code IN ('PET_SPECIES', 'PET_GENDER', 'PET_BREED_DOG', 'PET_BREED_CAT', 'WEBTOON_STYLE', 'WEBTOON_TAG', 'STORY_VISIBILITY');
