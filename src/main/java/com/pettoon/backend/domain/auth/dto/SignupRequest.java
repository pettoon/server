package com.pettoon.backend.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "회원가입 요청")
public record SignupRequest(

        @Schema(
                description = "카카오 Access Token",
                example = "kakao-access-token",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        @NotBlank(message = "카카오 Access Token은 필수입니다.")
        String accessToken,

        @Schema(
                description = "만 14세 이상 동의 여부",
                example = "true",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        @NotNull(message = "만 14세 이상 동의 여부는 필수입니다.")
        Boolean ageAgreed,

        @Schema(
                description = "서비스 이용약관 동의 여부",
                example = "true",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        @NotNull(message = "서비스 이용약관 동의 여부는 필수입니다.")
        Boolean termsAgreed,

        @Schema(
                description = "개인정보 처리방침 동의 여부",
                example = "true",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        @NotNull(message = "개인정보 처리방침 동의 여부는 필수입니다.")
        Boolean privacyAgreed

) {
}