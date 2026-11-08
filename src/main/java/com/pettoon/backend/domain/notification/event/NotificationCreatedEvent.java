package com.pettoon.backend.domain.notification.event;

public record NotificationCreatedEvent(
        Long recipientId,
        String title,
        String body
) {
}