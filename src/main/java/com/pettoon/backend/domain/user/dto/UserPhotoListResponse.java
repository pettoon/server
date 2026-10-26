package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내 원본 사진 목록 조회 응답")
public record UserPhotoListResponse(

        @Schema(description = "원본 사진 목록")
        List<UserPhotoItemResponse> photos,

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