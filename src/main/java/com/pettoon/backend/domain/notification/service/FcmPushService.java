
package com.pettoon.backend.domain.notification.service;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.pettoon.backend.domain.notification.entity.FcmToken;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class FcmPushService {

    @Nullable
    private final FirebaseMessaging firebaseMessaging;

    private final FcmTokenRepository fcmTokenRepository;
    private final FcmTokenCleanupService fcmTokenCleanupService;

    public FcmPushService(
            @Nullable FirebaseMessaging firebaseMessaging,
            FcmTokenRepository fcmTokenRepository,
            FcmTokenCleanupService fcmTokenCleanupService
    ) {
        this.firebaseMessaging = firebaseMessaging;
        this.fcmTokenRepository = fcmTokenRepository;
        this.fcmTokenCleanupService = fcmTokenCleanupService;
    }

    public void sendPush(
            Long recipientId,
            String title,
            String body,
            NotificationType type,
            Long storyId,
            Long actorUserId
    ) {
        if (firebaseMessaging == null) {
            log.debug("FCM 비활성 상태라 푸시를 보내지 않습니다: recipientId={}", recipientId);
            return;
        }

        List<FcmToken> tokens =
                fcmTokenRepository.findAllByUser_Id(recipientId);

        if (tokens.isEmpty()) {
            log.debug("FCM 토큰 없음: recipientId={}", recipientId);
            return;
        }

        Map<String, String> data =
                buildPushData(type, storyId, actorUserId);

        for (FcmToken fcmToken : tokens) {

            Message message = Message.builder()
                    .setToken(fcmToken.getToken())
                    .setNotification(
                            com.google.firebase.messaging.Notification.builder()
                                    .setTitle(title)
                                    .setBody(body == null ? "" : body)
                                    .build()
                    )
                    .putAllData(data)
                    .build();

            try {
                firebaseMessaging.send(message);

                log.debug(
                        "FCM 발송 성공: recipientId={}, tokenId={}",
                        recipientId,
                        fcmToken.getId()
                );

            } catch (FirebaseMessagingException e) {
                MessagingErrorCode errorCode =
                        e.getMessagingErrorCode();

                log.warn(
                        "FCM 발송 실패: recipientId={}, tokenId={}, errorCode={}",
                        recipientId,
                        fcmToken.getId(),
                        errorCode
                );

                if (errorCode == MessagingErrorCode.UNREGISTERED) {
                    try {
                        fcmTokenCleanupService.deleteInvalidToken(
                                fcmToken.getToken()
                        );

                        log.info(
                                "무효 FCM 토큰 삭제 완료: tokenId={}",
                                fcmToken.getId()
                        );

                    } catch (Exception cleanupException) {
                        log.error(
                                "무효 FCM 토큰 삭제 실패: tokenId={}",
                                fcmToken.getId(),
                                cleanupException
                        );
                    }
                }
            }
        }
    }

    static Map<String, String> buildPushData(
            NotificationType type,
            Long storyId,
            Long actorUserId
    ) {
        Map<String, String> data = new HashMap<>();

        data.put("type", type.name());

        switch (type) {
            case LIKE, COMMENT -> {
                if (storyId != null) {
                    data.put("storyId", storyId.toString());
                }
            }

            case FOLLOW -> {
                if (actorUserId != null) {
                    data.put("actorUserId", actorUserId.toString());
                }
            }
        }

        return data;
    }
}
