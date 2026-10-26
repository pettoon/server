package com.pettoon.backend.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Pawtory JWT 토큰 응답")
public record TokenResponse(

        @Schema(
                description = "Pawtory Access Token",
                example = "Pawtory-access-token"
        )
        String accessToken,

        @Schema(
                description = "Pawtory Refresh Token",
                example = "Pawtory-refresh-token"
        )
        String refreshToken

) {
}