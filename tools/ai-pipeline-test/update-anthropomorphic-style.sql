-- 그림체 문구 2건 수정
--  1) ANTHROPOMORPHIC: 단락 이름 Story -> Panel arc (서버가 붙이는 Story와 겹침 방지)
--  2) FLAT_COLOR: [SUBJECT] -> the pets in the photos
-- 개발 DB에 아직 실행하지 않았습니다. 실행 계정: pettoon_dev
BEGIN;
UPDATE common_codes
SET option_value = $p$Photorealistic anthropomorphism: every panel looks like a real camera photograph of the real pet doing an ordinary human daily-life activity.
Look: a high-quality natural photo with true fur texture (grain, density, direction, color variation), natural light and shadows, correct perspective, and true-to-life colors, using natural camera angles that suit each moment.
Pet: the exact same individual as in the photos in all three panels, with the same breed, coat color and markings, ear shape, face proportions, eyes, nose, and body proportions. Keep real animal anatomy: a natural animal face with natural animal expressions, and paws that stay paws (they hold or press objects without turning into hands).
Humanized action: only the behavior is human, such as sitting on a chair or using an everyday object, in a pose a real animal could plausibly take. Props look real in material and are sized to the pet.
Setting: one believable real-world place (room, cafe, living room, kitchen, or park) with soft natural or warm indoor light and a simple, uncluttered background. The pet is the clear visual center, and the setting and photo style stay the same in all panels.
Panel arc: a short, funny everyday moment told through action and expression only. If a Story description is given below, follow it for the content of the scenes. Panel 1 starts the situation, panel 2 develops it, and panel 3 ends with an unexpected, cute twist. Vary the pose, expression, and camera angle from panel to panel.
Framing: keep the pet and key props fully inside each panel, never cut off at the edges.$p$,
    updated_at = now()
WHERE group_code = 'WEBTOON_STYLE' AND code = 'ANTHROPOMORPHIC';

-- FLAT_COLOR: 문구에 그대로 남은 [SUBJECT] 자리표시자를 바꾼다 (나머지 문구는 그대로)
UPDATE common_codes
SET option_value = replace(option_value, '[SUBJECT]', 'the pets in the photos'),
    updated_at = now()
WHERE group_code = 'WEBTOON_STYLE' AND code = 'FLAT_COLOR'
  AND position('[SUBJECT]' in option_value) > 0;
COMMIT;

-- 실행 후 확인 (각각 1행, subj가 0이어야 함):
--   select code, length(option_value) len, position('[SUBJECT]' in option_value) subj,
--          position('Panel arc' in option_value) arc
--   from common_codes where group_code = 'WEBTOON_STYLE' and code in ('FLAT_COLOR','ANTHROPOMORPHIC');
