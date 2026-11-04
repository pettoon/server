package com.pettoon.backend.domain.notification.dto;

import com.pettoon.backend.domain.notification.entity.NotificationType;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long notificationId,
        NotificationType type,
        Long actorUserId,
        String actorNickname,
        String actorProfileImageUrl,
        String title,
        String body,
        Long storyId,
        LocalDateTime createdAt
) {
}