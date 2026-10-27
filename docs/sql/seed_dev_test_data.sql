-- seed_dev_test_data.sql
-- 목적: 개발 DB에 홈·캘린더·앨범·만화 생성 API를 시험할 테스트 데이터를 넣는다. (구현 순서 0단계)
-- 이 파일은 DML(INSERT)이며 초안입니다. 아직 어떤 DB에도 실행하지 않았고 PostgreSQL에서 문법도 검증하지 못했습니다.
-- 실행 계정: pettoon_dev, DBeaver 스크립트 실행(Alt + X)
--
-- 넣는 데이터 (모두 카카오 ID 900000001 사용자의 것. 실제 사용자와 겹치지 않는 가짜 값)
--   - 사용자 1명, 반려동물 1마리(코코)
--   - 최근 5일치 생성 건과 만화 5개 (오늘, 1일 전, ... 4일 전). 1일 전 만화는 즐겨찾기
--   - 앨범 1개 (만화 2개 포함)
--   - 1일 전 만화에 연결된 스토리 1개와 그 좋아요 1개, 댓글 1개 (만화 교체·삭제 때 스토리 삭제 시험용)
-- 이미지 경로는 실제 파일이 없는 자리 표시 값(seed/...)입니다.
-- 날짜는 DB 서버(UTC일 수 있음)의 CURRENT_DATE 기준이라 한국 시간과 하루 어긋날 수 있습니다.
--
-- 두 번 실행하면 카카오 ID 유니크 때문에 실패합니다. 다시 넣으려면 아래 "삭제" 구간을 먼저 실행하세요.

BEGIN;

INSERT INTO users (kakao_id, nickname, notification_enabled, created_at, updated_at)
VALUES (900000001, '[seed] 테스트유저', false, now(), now());

INSERT INTO pets (user_id, name, species, breed, gender, created_at, updated_at)
SELECT id, '코코', 'DOG', '웰시코기', 'MALE', now(), now()
FROM users WHERE kakao_id = 900000001;

-- 생성 건 5개 (오늘 ~ 4일 전)
INSERT INTO webtoon_generations
    (user_id, pet_id, prompt, style, source_image_urls, status, kind, record_date,
     result_image_url, result_cut_image_urls, ai_requested_at, created_at, updated_at)
SELECT u.id, p.id,
       '[seed] 오늘의 하루 ' || d.n,
       'LINE_ART',
       '["seed/source-1.png", "seed/source-2.png", "seed/source-3.png"]'::jsonb,
       'SUCCEEDED', 'CREATE',
       CURRENT_DATE - d.n,
       'seed/generation-' || d.n || '/result.png',
       jsonb_build_array(
           'seed/generation-' || d.n || '/cut-1.png',
           'seed/generation-' || d.n || '/cut-2.png',
           'seed/generation-' || d.n || '/cut-3.png'),
       now() - d.n * interval '1 day', now(), now()  -- AI 호출 시각은 날짜별로 (모두 오늘이면 하루 한도 2회를 넘어 D-1이 429가 됨)
FROM users u
JOIN pets p ON p.user_id = u.id
CROSS JOIN generate_series(0, 4) AS d(n)
WHERE u.kakao_id = 900000001;

-- 만화 5개 (생성 건 1개당 1개). 1일 전 만화는 즐겨찾기
INSERT INTO webtoons
    (generation_id, user_id, image_url, title, content, hashtags, record_date,
     is_favorite, created_at, updated_at)
SELECT g.id, g.user_id, g.result_image_url,
       '[seed] 제목',
       g.prompt,
       '["산책", "한강"]'::jsonb,
       g.record_date,
       (g.record_date = CURRENT_DATE - 1),
       now(), now()
FROM webtoon_generations g
JOIN users u ON u.id = g.user_id
WHERE u.kakao_id = 900000001 AND g.prompt LIKE '[seed]%';

-- 앨범 1개와 연결 (오늘, 1일 전 만화)
INSERT INTO albums (user_id, name, created_at, updated_at)
SELECT id, '[seed] 테스트 앨범', now(), now()
FROM users WHERE kakao_id = 900000001;

INSERT INTO album_webtoons (album_id, webtoon_id, created_at, updated_at)
SELECT a.id, w.id, now(), now()
FROM albums a
JOIN users u ON u.id = a.user_id
JOIN webtoons w ON w.user_id = u.id
WHERE u.kakao_id = 900000001
  AND a.name = '[seed] 테스트 앨범'
  AND w.record_date IN (CURRENT_DATE, CURRENT_DATE - 1);

-- 1일 전 만화에 연결된 스토리, 좋아요, 댓글
INSERT INTO stories (user_id, webtoon_id, source_image_urls, content, visibility, created_at, updated_at)
SELECT w.user_id, w.id, '[]'::jsonb, '[seed] 스토리', 'PUBLIC', now(), now()
FROM webtoons w
JOIN users u ON u.id = w.user_id
WHERE u.kakao_id = 900000001 AND w.record_date = CURRENT_DATE - 1;

INSERT INTO story_likes (story_id, user_id, created_at, updated_at)
SELECT s.id, s.user_id, now(), now()
FROM stories s
JOIN users u ON u.id = s.user_id
WHERE u.kakao_id = 900000001 AND s.content = '[seed] 스토리';

INSERT INTO story_comments (story_id, user_id, content, created_at, updated_at)
SELECT s.id, s.user_id, '[seed] 댓글', now(), now()
FROM stories s
JOIN users u ON u.id = s.user_id
WHERE u.kakao_id = 900000001 AND s.content = '[seed] 스토리';

COMMIT;

-- 확인 (읽기 전용). 기대값: users 1, pets 1, generations 5, webtoons 5, albums 1, album_webtoons 2, stories 1, story_likes 1, story_comments 1
--   SELECT (SELECT count(*) FROM users WHERE kakao_id = 900000001) AS users,
--          (SELECT count(*) FROM webtoons w JOIN users u ON u.id = w.user_id WHERE u.kakao_id = 900000001) AS webtoons,
--          (SELECT count(*) FROM stories s JOIN users u ON u.id = s.user_id WHERE u.kakao_id = 900000001) AS stories;

-- 삭제 (테스트 데이터를 모두 지움. 자식 테이블부터 지워야 외래키 오류가 나지 않음):
--   BEGIN;
--   DELETE FROM story_comment_likes WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM story_comments WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM story_likes WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM stories WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM album_webtoons WHERE album_id IN (SELECT id FROM albums WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001));
--   DELETE FROM albums WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM webtoons WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM webtoon_generations WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM photos WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM pets WHERE user_id IN (SELECT id FROM users WHERE kakao_id = 900000001);
--   DELETE FROM users WHERE kakao_id = 900000001;
--   COMMIT;
