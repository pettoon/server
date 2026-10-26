package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "프로필 소개 수정 요청")
public record UserIntroductionRequest(

        @Schema(
                description = "수정할 프로필 소개글",
                example = "산책이랑 간식을 제일 좋아해요!",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String introduction

) {
}