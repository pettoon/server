package com.pettoon.backend.domain.user.controller;

import com.pettoon.backend.domain.user.dto.UserMeResponse;
import com.pettoon.backend.domain.user.service.UserMeService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "User", description = "사용자 마이페이지 및 프로필 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users/me")
public class UserMeController {

    private final UserMeService userMeService;

    @Operation(
            summary = "내 정보 조회",
            description = "앱을 시작할 때 화면 분기(약관 동의 여부, 반려동물 등록 여부)와 홈 인사말에 쓸 내 정보를 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "401", description = "토큰이 없거나 유효하지 않음, 사용자가 없음")
    @GetMapping
    public ResponseEntity<BaseResponse<UserMeResponse>> getMe(
            @AuthenticationPrincipal Long userId
    ) {
        return ResponseEntity.ok(BaseResponse.success(userMeService.getMe(userId)));
    }
}
