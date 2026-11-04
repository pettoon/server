package com.pettoon.backend.domain.notification.dto;

import com.pettoon.backend.domain.notification.entity.NotificationSetting;

public record NotificationSettingResponse(
        boolean likeEnabled,
        boolean commentEnabled,
        boolean followEnabled
) {

    public static NotificationSettingResponse from(NotificationSetting setting) {
        return new NotificationSettingResponse(
                setting.isLikeEnabled(),
                setting.isCommentEnabled(),
                setting.isFollowEnabled()
        );
    }
}