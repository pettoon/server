
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 등록 응답")
public record StoryCreateResponse(

        @Schema(description = "스토리 ID", example = "25")
        Long storyId,

        @Schema(description = "웹툰 ID", example = "12")
        Long webtoonId,

        @Schema(description = "웹툰 이미지 URL",
                example = "https://example.com/webtoon.jpg")
        String imageUrl,

        @Schema(description = "공개 범위", example = "PUBLIC")
        String visibility,

        @Schema(description = "원본 사진 비공개 여부 (true: 비공개, false: 공개)",
                example = "false")
        Boolean sourceImagesPrivate,

        @Schema(description = "스토리 등록 일시",
                example = "2026-10-23T17:30:00")
        String createdAt
) {
}
