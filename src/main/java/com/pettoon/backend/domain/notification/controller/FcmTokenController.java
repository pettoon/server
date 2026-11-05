package com.pettoon.backend.domain.notification.controller;

import com.pettoon.backend.domain.notification.dto.FcmTokenRegisterRequest;
import com.pettoon.backend.domain.notification.service.FcmTokenService;
import com.pettoon.backend.global.common.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fcm-tokens")
@RequiredArgsConstructor
@Tag(name = "FCM Token", description = "FCM 토큰 관리 API")
@SecurityRequirement(name = "bearerAuth")
public class FcmTokenController {

    private final FcmTokenService fcmTokenService;

    @Operation(
            summary = "FCM 토큰 등록",
            description = "로그인한 사용자의 기기 FCM 토큰을 등록하거나 갱신합니다."
    )
    @PostMapping
    public ResponseEntity<BaseResponse<Void>> register(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody FcmTokenRegisterRequest request
    ) {
        fcmTokenService.register(userId, request);

        return ResponseEntity.ok(BaseResponse.success(null));
    }

    @Operation(
            summary = "FCM 토큰 삭제",
            description = "로그인한 사용자의 특정 기기 FCM 토큰을 삭제합니다."
    )
    @DeleteMapping
    public ResponseEntity<BaseResponse<Void>> delete(
            @AuthenticationPrincipal Long userId,
            @RequestParam String deviceId
    ) {
        fcmTokenService.delete(userId, deviceId);

        return ResponseEntity.ok(BaseResponse.success(null));
    }
}