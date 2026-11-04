package com.pettoon.backend.domain.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record NotificationSettingUpdateRequest(

        @Schema(
                description = "좋아요 알림 활성화 여부",
                example = "false",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED
        )
        Boolean likeEnabled,

        @Schema(
                description = "댓글 알림 활성화 여부",
                example = "true",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED
        )
        Boolean commentEnabled,

        @Schema(
                description = "팔로우 알림 활성화 여부",
                example = "false",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED
        )
        Boolean followEnabled
) {
}