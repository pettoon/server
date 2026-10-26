
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 댓글 등록 요청")
public record StoryCommentCreateRequest(

        @Schema(description = "댓글 내용",
                example = "웹툰 너무 귀여워요!",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String content,

        @Schema(description = "부모 댓글 ID (일반 댓글이면 null)",
                example = "13",
                nullable = true)
        Long parentCommentId
) {
}
