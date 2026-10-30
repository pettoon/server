
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 댓글 등록 응답")
public record StoryCommentCreateResponse(

        @Schema(description = "생성된 댓글 ID", example = "13")
        Long commentId,

        @Schema(description = "스토리 ID", example = "25")
        Long storyId,

        @Schema(description = "부모 댓글 ID",
                nullable = true)
        Long parentCommentId,

        @Schema(description = "댓글 작성자 ID", example = "3")
        Long userId,

        @Schema(description = "댓글 작성자의 반려동물 이름", example = "초코")
        String nickname,

        @Schema(description = "작성자 프로필 이미지 URL",
                example = "https://example.com/profile.jpg",
                nullable = true)
        String profileImageUrl,

        @Schema(description = "댓글 내용", example = "초코 웹툰 너무 귀여워요!")
        String content,

        @Schema(description = "본인 댓글 여부", example = "true")
        Boolean isOwner,

        @Schema(description = "댓글 작성 일시",
                example = "2026-10-23T21:30:00")
        String createdAt,

        @Schema(description = "댓글 수정 일시",
                example = "2026-10-23T21:30:00")
        String updatedAt
) {
}
