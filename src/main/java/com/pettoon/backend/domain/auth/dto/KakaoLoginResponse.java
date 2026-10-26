package com.pettoon.backend.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "카카오 로그인 응답")
public record KakaoLoginResponse(

        @Schema(
                description = "기존 회원 여부",
                example = "true"
        )
        Boolean registered,

        @Schema(
                description = "카카오 계정 닉네임",
                example = "홍길동"
        )
        String nickname,

        @Schema(
                description = "카카오 계정 이메일",
                example = "example@kakao.com",
                nullable = true
        )
        String email,

        @Schema(
                description = "Pawtory JWT 토큰 정보 (기존 회원에게 발급)",
                nullable = true
        )
        TokenResponse token

) {
}