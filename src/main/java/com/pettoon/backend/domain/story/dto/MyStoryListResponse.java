package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내 스토리 목록 조회 응답")
public record MyStoryListResponse(

        @Schema(description = "내 스토리 목록")
        List<MyStoryItemResponse> stories,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        Boolean hasNext,

        @Schema(description = "다음 페이지 조회 커서",
                example = "12", nullable = true)
        Long nextCursor
) {
}