package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 좋아요 응답")
public record StoryLikeResponse(

        @Schema(description = "스토리 ID", example = "25")
        Long storyId,

        @Schema(description = "스토리의 전체 좋아요 수", example = "24")
        Integer likeCount,

        @Schema(description = "현재 사용자의 좋아요 여부", example = "true")
        Boolean isLiked
) {
}
