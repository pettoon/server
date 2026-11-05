package com.pettoon.backend.domain.notification.dto;

import jakarta.validation.constraints.NotBlank;

public record FcmTokenRegisterRequest(

        @NotBlank(message = "FCM 토큰은 필수입니다.")
        String token,

        @NotBlank(message = "기기 ID는 필수입니다.")
        String deviceId

) {
}