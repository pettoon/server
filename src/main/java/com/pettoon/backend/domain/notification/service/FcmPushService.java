package com.pettoon.backend.domain.notification.service;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.pettoon.backend.domain.notification.entity.FcmToken;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FcmPushService {

    private final FirebaseMessaging firebaseMessaging;
    private final FcmTokenRepository fcmTokenRepository;
    private final FcmTokenCleanupService fcmTokenCleanupService;

    public void sendPush(
            Long recipientId,
            String title,
            String body
    ) {
        // 1. 수신자의 모든 FCM 토큰 조회
        List<FcmToken> tokens =
                fcmTokenRepository.findAllByUser_Id(recipientId);

        if (tokens.isEmpty()) {
            log.debug("FCM 토큰 없음: recipientId={}", recipientId);
            return;
        }

        // 2. 각 기기에 푸시 알림 발송
        for (FcmToken fcmToken : tokens) {

            Message message = Message.builder()
                    .setToken(fcmToken.getToken())
                    .setNotification(
                            com.google.firebase.messaging.Notification.builder()
                                    .setTitle(title)
                                    .setBody(body == null ? "" : body)
                                    .build()
                    )
                    .build();

            try {
                firebaseMessaging.send(message);

                log.debug(
                        "FCM 발송 성공: recipientId={}, tokenId={}",
                        recipientId,
                        fcmToken.getId()
                );

            } catch (FirebaseMessagingException e) {

                MessagingErrorCode errorCode = e.getMessagingErrorCode();

                log.warn(
                        "FCM 발송 실패: recipientId={}, tokenId={}, errorCode={}",
                        recipientId,
                        fcmToken.getId(),
                        errorCode
                );

                // Firebase에서 등록 해제된 토큰이라고 확인된 경우에만 삭제
                if (errorCode == MessagingErrorCode.UNREGISTERED) {
                    try {
                        fcmTokenCleanupService.deleteInvalidToken(fcmToken.getToken());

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
}