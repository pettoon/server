package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내 웹툰 목록 조회 응답")
public record UserWebtoonListResponse(

        @Schema(description = "전체 웹툰 수", example = "24")
        Integer totalCount,

        @Schema(description = "이번 달 웹툰 수", example = "6")
        Integer monthlyCount,

        @Schema(description = "웹툰 목록")
        List<UserWebtoonItemResponse> webtoons,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        Boolean hasNext,

        @Schema(
                description = "다음 페이지 조회 커서",
                example = "21",
                nullable = true
        )
        Long nextCursor
) {
}