-- 스토리 원본 이미지 목록 컬럼 추가
ALTER TABLE stories
    ADD COLUMN IF NOT EXISTS source_image_urls
    jsonb NOT NULL DEFAULT '[]'::jsonb;

-- 원본 이미지는 최대 3장까지 허용
ALTER TABLE stories
    ADD CONSTRAINT ck_stories_source_max3
    CHECK (
        jsonb_typeof(source_image_urls) = 'array'
        AND jsonb_array_length(source_image_urls) <= 3
    );

COMMENT ON COLUMN stories.source_image_urls
    IS '스토리 원본 이미지 목록(jsonb 배열, 최대 3장)';