package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "사용자 닉네임 검색 응답")
public record UserSearchResponse(

        @Schema(description = "검색된 사용자 목록")
        List<UserSearchItemResponse> users,

        @Schema(description = "다음 페이지 존재 여부", example = "false")
        Boolean hasNext,

        @Schema(
                description = "다음 페이지 조회 커서",
                example = "21",
                nullable = true
        )
        Long nextCursor

) {
}