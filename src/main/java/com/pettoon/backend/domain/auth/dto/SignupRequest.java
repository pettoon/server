package com.pettoon.backend.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "회원가입 요청")
public record SignupRequest(

        @Schema(
                description = "카카오 Access Token",
                example = "kakao-access-token",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String accessToken,

        @Schema(
                description = "만 14세 이상 동의 여부",
                example = "true",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Boolean ageAgreed,

        @Schema(
                description = "서비스 이용약관 동의 여부",
                example = "true",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Boolean termsAgreed,

        @Schema(
                description = "개인정보 처리방침 동의 여부",
                example = "true",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Boolean privacyAgreed

) {
}