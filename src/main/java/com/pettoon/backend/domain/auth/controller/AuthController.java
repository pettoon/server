
package com.pettoon.backend.domain.auth.controller;

import com.pettoon.backend.domain.auth.dto.KakaoLoginRequest;
import com.pettoon.backend.domain.auth.dto.KakaoLoginResponse;
import com.pettoon.backend.domain.auth.dto.SignupRequest;
import com.pettoon.backend.domain.auth.dto.TokenReissueRequest;
import com.pettoon.backend.domain.auth.dto.TokenResponse;
import com.pettoon.backend.domain.auth.service.AuthService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth", description = "인증 및 회원가입 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    @Operation(
            summary = "카카오 로그인",
            description = "카카오 Access Token을 검증하고 기존 회원 여부를 확인합니다."
    )
    @ApiResponse(responseCode = "200", description = "로그인 성공")
    @PostMapping("/kakao")
    public ResponseEntity<BaseResponse<KakaoLoginResponse>> kakaoLogin(
            @Valid @RequestBody KakaoLoginRequest request
    ) {
        KakaoLoginResponse response =
                authService.loginWithKakao(request.accessToken());

        return ResponseEntity.ok(BaseResponse.success(response));
    }

    @Operation(
            summary = "회원가입",
            description = "카카오 Access Token을 검증하고 필수 약관 동의 후 회원가입합니다."
    )
    @ApiResponse(responseCode = "200", description = "회원가입 성공")
    @PostMapping("/signup")
    public ResponseEntity<BaseResponse<TokenResponse>> signup(
            @Valid @RequestBody SignupRequest request
    ) {
        TokenResponse response = authService.signup(request);

        return ResponseEntity.ok(BaseResponse.success(response));
    }

    @Operation(
            summary = "JWT 토큰 재발급",
            description = "Refresh Token을 검증하고 새로운 Access Token과 Refresh Token을 발급합니다."
    )
    @ApiResponse(responseCode = "200", description = "토큰 재발급 성공")
    @PostMapping("/reissue")
    public ResponseEntity<BaseResponse<TokenResponse>> reissue(
            @Valid @RequestBody TokenReissueRequest request
    ) {
        TokenResponse response = authService.reissue(request);

        return ResponseEntity.ok(BaseResponse.success(response));
    }

    @Operation(
            summary = "로그아웃",
            description = "현재 사용자의 로그아웃을 처리합니다.",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponse(responseCode = "200", description = "로그아웃 성공")
    @PostMapping("/logout")
    public ResponseEntity<BaseResponse<Void>> logout() {
        return notImplemented();
    }

    private <T> ResponseEntity<BaseResponse<T>> notImplemented() {
        return ResponseEntity
                .status(HttpStatus.NOT_IMPLEMENTED)
                .body(BaseResponse.fail(501, "아직 구현되지 않은 API입니다."));
    }
}
