package com.pettoon.backend.domain.notification.controller;

import com.pettoon.backend.domain.notification.dto.NotificationListResponse;
import com.pettoon.backend.domain.notification.service.NotificationService;
import com.pettoon.backend.global.common.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/notifications")
@Tag(name = "Notification", description = "알림 API")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(
            summary = "알림 목록 조회",
            description = "로그인한 사용자의 알림 목록을 커서 기반으로 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "알림 목록 조회 성공")
    public ResponseEntity<BaseResponse<NotificationListResponse>> getNotifications(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(required = false) Integer size
    ) {
        NotificationListResponse response =
                notificationService.getNotifications(userId, cursor, size);

        return ResponseEntity.ok(BaseResponse.success(response));
    }
}