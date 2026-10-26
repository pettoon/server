package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "사용자 프로필 스토리 항목")
public record UserProfileStoryResponse(

        @Schema(description = "스토리 ID", example = "30")
        Long storyId,

        @Schema(
                description = "스토리 웹툰 이미지 URL",
                example = "https://example.com/story.jpg"
        )
        String imageUrl,

        @Schema(
                description = "스토리 작성 일시",
                example = "2026-10-24T15:00:00"
        )
        String createdAt

) {
}