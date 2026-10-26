
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 대댓글 응답")
public record StoryCommentReplyResponse(

        @Schema(description = "댓글 ID", example = "14")
        Long commentId,

        @Schema(description = "부모 댓글 ID", example = "13")
        Long parentCommentId,

        @Schema(description = "작성자 ID", example = "12")
        Long userId,

        @Schema(description = "작성자 닉네임", example = "초코")
        String nickname,

        @Schema(description = "작성자 프로필 이미지 URL",
                example = "https://example.com/profile.jpg",
                nullable = true)
        String profileImageUrl,

        @Schema(description = "대댓글 내용", example = "감사합니다!")
        String content,

        @Schema(description = "좋아요 수", example = "3")
        Integer likeCount,

        @Schema(description = "좋아요 여부", example = "false")
        Boolean isLiked,

        @Schema(description = "본인 댓글 여부", example = "true")
        Boolean isOwner,

        @Schema(description = "작성 일시",
                example = "2026-10-25T14:35:00")
        String createdAt,

        @Schema(description = "수정 일시",
                example = "2026-10-25T14:35:00")
        String updatedAt
) {
}
