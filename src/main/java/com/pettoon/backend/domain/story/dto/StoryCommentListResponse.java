
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "스토리 댓글 목록 조회 응답")
public record StoryCommentListResponse(

        @Schema(description = "댓글 목록")
        List<StoryCommentItemResponse> comments,

        @Schema(description = "다음 페이지 존재 여부", example = "false")
        Boolean hasNext,

        @Schema(description = "다음 페이지 조회 커서",
                example = "13", nullable = true)
        Long nextCursor
) {
}
