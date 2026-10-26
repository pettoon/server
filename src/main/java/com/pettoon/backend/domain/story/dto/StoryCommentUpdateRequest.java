
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 댓글 수정 요청")
public record StoryCommentUpdateRequest(

        @Schema(description = "수정할 댓글 내용",
                example = "수정된 댓글입니다.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String content
) {
}
