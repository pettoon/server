
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 댓글 좋아요 응답")
public record StoryCommentLikeResponse(

        @Schema(description = "댓글 ID", example = "13")
        Long commentId,

        @Schema(description = "댓글 좋아요 수", example = "7")
        Integer likeCount,

        @Schema(description = "현재 사용자의 좋아요 여부", example = "false")
        Boolean isLiked
) {
}
