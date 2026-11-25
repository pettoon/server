package com.pettoon.backend.domain.notification.event;

import com.pettoon.backend.domain.notification.service.FcmPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final FcmPushService fcmPushService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleNotificationCreated(NotificationCreatedEvent event) {

        try {
            fcmPushService.sendPush(
                    event.recipientId(),
                    event.title(),
                    event.body(),
                    event.type(),
                    event.storyId(),
                    event.actorUserId()
            );

        } catch (Exception e) {
            log.error(
                    "FCM 푸시 발송 처리 실패: recipientId={}",
                    event.recipientId(),
                    e
            );
        }
    }
}