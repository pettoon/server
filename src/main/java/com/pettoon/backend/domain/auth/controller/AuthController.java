
package com.pettoon.backend.domain.auth.controller;

import com.pettoon.backend.domain.auth.dto.KakaoLoginRequest;
import com.pettoon.backend.domain.auth.dto.KakaoLoginResponse;
import com.pettoon.backend.domain.auth.dto.ReviewLoginRequest;
import com.pettoon.backend.domain.auth.dto.SignupRequest;
import com.pettoon.backend.domain.auth.dto.TokenReissueRequest;
import com.pettoon.backend.domain.auth.dto.TokenResponse;
import com.pettoon.backend.domain.auth.service.AuthService;
import com.pettoon.backend.domain.auth.service.ReviewLoginService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth", description = "인증 및 회원가입 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final ReviewLoginService reviewLoginService;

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
            summary = "검수 계정 로그인",
            description = "스토어(Google Play) 검수 전용 로그인입니다. 카카오 계정이 없는 검수자가 서버에 설정된 아이디·비밀번호로 "
                    + "들어오면 검수 전용 사용자의 JWT를 발급합니다. 서버에 설정이 없으면 항상 401(2011)이고, "
                    + "틀린 시도가 10분에 10번을 넘으면 429(4005)입니다. 일반 사용자는 쓰지 않습니다."
    )
    @ApiResponse(responseCode = "200", description = "로그인 성공")
    @ApiResponse(responseCode = "401", description = "아이디 또는 비밀번호가 틀림, 또는 기능이 꺼져 있음 (2011)")
    @ApiResponse(responseCode = "429", description = "틀린 시도가 너무 많음 (4005)")
    @PostMapping("/review-login")
    public ResponseEntity<BaseResponse<TokenResponse>> reviewLogin(
            @Valid @RequestBody ReviewLoginRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(reviewLoginService.login(request)));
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
            description = "인증된 사용자의 Refresh Token 정보를 삭제하여 로그아웃합니다."
    )
    @ApiResponse(responseCode = "200", description = "로그아웃 성공")
    @PostMapping("/logout")
    public ResponseEntity<BaseResponse<Void>> logout(
            @AuthenticationPrincipal Long userId
    ) {
        authService.logout(userId);

        return ResponseEntity.ok(BaseResponse.success(null));
    }

}
