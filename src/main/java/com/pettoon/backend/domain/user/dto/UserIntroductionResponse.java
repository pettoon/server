package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "프로필 소개 수정 응답")
public record UserIntroductionResponse(

        @Schema(description = "사용자 ID", example = "12")
        Long userId,

        @Schema(description = "수정된 프로필 소개글", example = "산책이랑 간식을 제일 좋아해요!")
        String introduction,

        @Schema(
                description = "소개글 수정 일시",
                example = "2026-10-25T18:30:00"
        )
        String updatedAt

) {
}