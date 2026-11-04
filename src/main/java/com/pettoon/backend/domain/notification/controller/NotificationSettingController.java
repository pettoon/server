package com.pettoon.backend.domain.notification.controller;

import com.pettoon.backend.domain.notification.dto.NotificationSettingResponse;
import com.pettoon.backend.domain.notification.dto.NotificationSettingUpdateRequest;
import com.pettoon.backend.domain.notification.service.NotificationSettingService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Notification", description = "알림 및 알림 설정 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users/me/notification-settings")
public class NotificationSettingController {

    private final NotificationSettingService notificationSettingService;

    @Operation(
            summary = "알림 설정 조회",
            description = "로그인한 사용자의 좋아요, 댓글, 팔로우 알림 설정을 조회합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "알림 설정 조회 성공"
    )
    @GetMapping
    public ResponseEntity<BaseResponse<NotificationSettingResponse>> getSettings(
            @AuthenticationPrincipal Long userId
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        notificationSettingService.getSettings(userId)
                )
        );
    }

    @Operation(
            summary = "알림 설정 변경",
            description = "로그인한 사용자의 좋아요, 댓글, 팔로우 알림 설정을 변경합니다. " +
                    "요청에 포함되지 않은 항목은 기존 설정을 유지합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "알림 설정 변경 성공"
    )
    @PatchMapping
    public ResponseEntity<BaseResponse<NotificationSettingResponse>> updateSettings(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody NotificationSettingUpdateRequest request
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        notificationSettingService.updateSettings(userId, request)
                )
        );
    }
}