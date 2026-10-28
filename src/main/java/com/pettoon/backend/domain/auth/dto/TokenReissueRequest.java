package com.pettoon.backend.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "토큰 재발급 요청")
public record TokenReissueRequest(

        @Schema(
                description = "Pettoon Refresh Token",
                example = "Pettoon-refresh-token",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        @NotBlank(message = "Refresh Token은 필수입니다.")
        String refreshToken

) {
}