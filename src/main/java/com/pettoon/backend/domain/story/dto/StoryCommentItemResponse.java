
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "스토리 댓글 목록 항목")
public record StoryCommentItemResponse(

        @Schema(description = "댓글 ID", example = "13")
        Long commentId,

        @Schema(description = "작성자 ID", example = "7")
        Long userId,

        @Schema(description = "작성자 닉네임", example = "두부")
        String nickname,

        @Schema(description = "작성자 프로필 이미지 URL",
                example = "https://example.com/profile.jpg",
                nullable = true)
        String profileImageUrl,

        @Schema(description = "댓글 내용", example = "웹툰 너무 귀여워요!")
        String content,

        @Schema(description = "부모 댓글 ID",
                nullable = true)
        Long parentCommentId,

        @Schema(description = "좋아요 수", example = "8")
        Integer likeCount,

        @Schema(description = "좋아요 여부", example = "true")
        Boolean isLiked,

        @Schema(description = "대댓글 수", example = "2")
        Integer replyCount,

        @Schema(description = "본인 댓글 여부", example = "false")
        Boolean isOwner,

        @Schema(description = "작성 일시",
                example = "2026-10-25T14:30:00")
        String createdAt,

        @Schema(description = "수정 일시",
                example = "2026-10-25T14:30:00")
        String updatedAt,

        @Schema(description = "대댓글 목록")
        List<StoryCommentReplyResponse> replies
) {
}
