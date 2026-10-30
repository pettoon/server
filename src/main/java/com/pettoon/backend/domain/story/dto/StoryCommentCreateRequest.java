package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "스토리 댓글 등록 요청")
public record StoryCommentCreateRequest(

        @NotBlank(message = "댓글 내용을 입력해주세요.")
        @Size(max = 1000, message = "댓글은 최대 1000자까지 입력할 수 있습니다.")
        @Schema(
                description = "댓글 내용",
                example = "웹툰 너무 귀여워요!",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String content,

        @Schema(
                description = "부모 댓글 ID (일반 댓글이면 null)",
                example = "13",
                nullable = true
        )
        Long parentCommentId
) {
}