package com.pettoon.backend.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "카카오 로그인 요청")
public record KakaoLoginRequest(

        @Schema(
                description = "카카오 SDK에서 발급받은 Access Token",
                example = "kakao-access-token",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String accessToken

) {
}