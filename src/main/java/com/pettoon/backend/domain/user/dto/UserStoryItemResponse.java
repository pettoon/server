package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "내 스토리 목록 항목")
public record UserStoryItemResponse(

        @Schema(description = "스토리 ID", example = "1")
        Long storyId,

        @Schema(
                description = "스토리에 연결된 웹툰 이미지 URL(임시 주소)",
                example = "https://example.com/story.jpg"
        )
        String imageUrl,

        @Schema(description = "공개 범위 (PUBLIC, FRIENDS)", example = "PUBLIC")
        String visibility,

        @Schema(
                description = "스토리 작성 일시",
                example = "2026-10-20T14:30:00"
        )
        String createdAt
) {
}
