
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 댓글 수정 응답")
public record StoryCommentUpdateResponse(

        @Schema(description = "수정된 댓글 ID", example = "13")
        Long commentId,

        @Schema(description = "스토리 ID", example = "25")
        Long storyId,

        @Schema(description = "댓글 작성자 ID", example = "3")
        Long userId,

        @Schema(description = "수정된 댓글 내용", example = "수정된 댓글입니다.")
        String content,

        @Schema(description = "댓글 최초 작성 일시",
                example = "2026-10-23T21:30:00")
        String createdAt,

        @Schema(description = "댓글 수정 일시",
                example = "2026-10-23T21:45:00")
        String updatedAt
) {
}
