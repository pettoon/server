package com.pettoon.backend.domain.notification.service;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.pettoon.backend.domain.notification.entity.FcmToken;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class FcmPushService {

    /** 인증 파일이 없는 환경에서는 FirebaseMessaging 빈이 없어 null이다. 이때는 푸시를 보내지 않는다. */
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
            String body
    ) {
        if (firebaseMessaging == null) {
            log.debug("FCM 비활성 상태라 푸시를 보내지 않습니다: recipientId={}", recipientId);
            return;
        }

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