
package com.pettoon.backend.domain.notification.service;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.pettoon.backend.domain.notification.entity.FcmToken;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FcmPushServiceTest {

    @Mock
    private FirebaseMessaging firebaseMessaging;

    @Mock
    private FcmTokenRepository fcmTokenRepository;

    @Mock
    private FcmTokenCleanupService fcmTokenCleanupService;

    @InjectMocks
    private FcmPushService fcmPushService;

    @Test
    void FCM_토큰이_없으면_푸시를_발송하지_않는다()
            throws FirebaseMessagingException {

        Long recipientId = 1L;

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of());

        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다.",
                NotificationType.FOLLOW,
                null,
                3L
        );

        verify(firebaseMessaging, never())
                .send(any(Message.class));

        verifyNoInteractions(fcmTokenCleanupService);
    }

    @Test
    void FCM_토큰이_있으면_푸시를_발송한다()
            throws FirebaseMessagingException {

        Long recipientId = 1L;

        FcmToken token = mock(FcmToken.class);

        when(token.getToken())
                .thenReturn("test-fcm-token");

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of(token));

        when(firebaseMessaging.send(any(Message.class)))
                .thenReturn("test-message-id");

        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다.",
                NotificationType.FOLLOW,
                null,
                3L
        );

        verify(firebaseMessaging, times(1))
                .send(any(Message.class));

        verifyNoInteractions(fcmTokenCleanupService);
    }

    @Test
    void FCM_토큰이_등록해제되면_삭제한다()
            throws FirebaseMessagingException {

        Long recipientId = 1L;
        String tokenValue = "invalid-fcm-token";

        FcmToken token = mock(FcmToken.class);

        when(token.getToken())
                .thenReturn(tokenValue);

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of(token));

        FirebaseMessagingException exception =
                mock(FirebaseMessagingException.class);

        when(exception.getMessagingErrorCode())
                .thenReturn(MessagingErrorCode.UNREGISTERED);

        when(firebaseMessaging.send(any(Message.class)))
                .thenThrow(exception);

        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다.",
                NotificationType.FOLLOW,
                null,
                3L
        );

        verify(fcmTokenCleanupService, times(1))
                .deleteInvalidToken(tokenValue);
    }

    @Test
    void FCM_일시적인_오류에서는_토큰을_삭제하지_않는다()
            throws FirebaseMessagingException {

        Long recipientId = 1L;

        FcmToken token = mock(FcmToken.class);

        when(token.getToken())
                .thenReturn("valid-fcm-token");

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of(token));

        FirebaseMessagingException exception =
                mock(FirebaseMessagingException.class);

        when(exception.getMessagingErrorCode())
                .thenReturn(MessagingErrorCode.UNAVAILABLE);

        when(firebaseMessaging.send(any(Message.class)))
                .thenThrow(exception);

        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다.",
                NotificationType.FOLLOW,
                null,
                3L
        );

        verify(firebaseMessaging, times(1))
                .send(any(Message.class));

        verifyNoInteractions(fcmTokenCleanupService);
    }

    @Test
    void LIKE_알림에는_type과_storyId를_포함한다() {

        Map<String, String> data =
                FcmPushService.buildPushData(
                        NotificationType.LIKE,
                        21L,
                        3L
                );

        assertThat(data)
                .containsEntry("type", "LIKE")
                .containsEntry("storyId", "21")
                .doesNotContainKey("actorUserId");
    }

    @Test
    void COMMENT_알림에는_type과_storyId를_포함한다() {

        Map<String, String> data =
                FcmPushService.buildPushData(
                        NotificationType.COMMENT,
                        25L,
                        3L
                );

        assertThat(data)
                .containsEntry("type", "COMMENT")
                .containsEntry("storyId", "25")
                .doesNotContainKey("actorUserId");
    }

    @Test
    void FOLLOW_알림에는_type과_actorUserId를_포함한다() {

        Map<String, String> data =
                FcmPushService.buildPushData(
                        NotificationType.FOLLOW,
                        null,
                        7L
                );

        assertThat(data)
                .containsEntry("type", "FOLLOW")
                .containsEntry("actorUserId", "7")
                .doesNotContainKey("storyId");
    }
}
