package com.pettoon.backend.domain.notification.event;

import com.pettoon.backend.domain.notification.entity.NotificationType;

public record NotificationCreatedEvent(
        Long recipientId,
        String title,
        String body,
        NotificationType type,
        Long storyId,
        Long actorUserId
) {
}