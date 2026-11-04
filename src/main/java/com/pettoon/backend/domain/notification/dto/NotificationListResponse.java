package com.pettoon.backend.domain.notification.dto;

import java.util.List;

public record NotificationListResponse(
        List<NotificationResponse> notifications,
        boolean hasNext,
        Long nextCursor
) {
}