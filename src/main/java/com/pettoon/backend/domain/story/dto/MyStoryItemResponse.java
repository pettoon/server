package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "내 스토리 목록 항목")
public record MyStoryItemResponse(

        @Schema(description = "스토리 ID", example = "12")
        Long storyId,

        @Schema(description = "스토리 웹툰 이미지 URL",
                example = "https://example.com/webtoon.jpg")
        String imageUrl,

        @Schema(description = "스토리 작성 일시",
                example = "2026-10-23T15:30:00")
        String createdAt
) {
}