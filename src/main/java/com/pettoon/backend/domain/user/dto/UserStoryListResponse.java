package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "내 스토리 목록 조회 응답")
public record UserStoryListResponse(

        @Schema(description = "내가 작성한 스토리 목록(최신순)")
        List<UserStoryItemResponse> stories,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        boolean hasNext,

        @Schema(description = "다음 페이지 조회 커서(마지막 스토리 ID). 없으면 null", nullable = true)
        Long nextCursor,

        @Schema(description = "내 스토리 전체 개수", example = "16")
        long totalCount
) {
}
