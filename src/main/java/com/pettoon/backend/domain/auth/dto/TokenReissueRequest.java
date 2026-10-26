package com.pettoon.backend.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "토큰 재발급 요청")
public record TokenReissueRequest(

        @Schema(
                description = "Pawtory Refresh Token",
                example = "Pawtory-refresh-token",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String refreshToken

) {
}