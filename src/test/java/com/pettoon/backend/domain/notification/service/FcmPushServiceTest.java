package com.pettoon.backend.domain.notification.service;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.ErrorCode;
import com.google.firebase.FirebaseException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.google.firebase.messaging.Message;
import com.pettoon.backend.domain.notification.entity.FcmToken;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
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

        // given
        Long recipientId = 1L;

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of());

        // when
        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다."
        );

        // then
        verify(firebaseMessaging, never()).send(any());
        verifyNoInteractions(fcmTokenCleanupService);
    }

    @Test
    void FCM_토큰이_있으면_푸시를_발송한다()
            throws FirebaseMessagingException {

        // given
        Long recipientId = 1L;

        FcmToken fcmToken = mock(FcmToken.class);

        when(fcmToken.getToken()).thenReturn("test-fcm-token");

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of(fcmToken));

        when(firebaseMessaging.send(any(Message.class)))
                .thenReturn("test-message-id");

        // when
        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다."
        );

        // then
        ArgumentCaptor<Message> messageCaptor =
                ArgumentCaptor.forClass(Message.class);

        verify(firebaseMessaging, times(1))
                .send(messageCaptor.capture());

        Message sentMessage = messageCaptor.getValue();

        verify(firebaseMessaging, times(1))
                .send(any(Message.class));

        verifyNoInteractions(fcmTokenCleanupService);

        verifyNoInteractions(fcmTokenCleanupService);
    }

    @Test
    void FCM_토큰이_등록해제되면_삭제한다()
            throws FirebaseMessagingException {

        // given
        Long recipientId = 1L;
        String token = "invalid-fcm-token";

        FcmToken fcmToken = mock(FcmToken.class);

        when(fcmToken.getToken()).thenReturn(token);

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of(fcmToken));

        FirebaseMessagingException exception =
                mock(FirebaseMessagingException.class);

        when(exception.getMessagingErrorCode())
                .thenReturn(MessagingErrorCode.UNREGISTERED);

        when(firebaseMessaging.send(any(Message.class)))
                .thenThrow(exception);

        // when
        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다."
        );

        // then
        verify(fcmTokenCleanupService, times(1))
                .deleteInvalidToken(token);
    }

    @Test
    void FCM_일시적인_오류에서는_토큰을_삭제하지_않는다()
            throws FirebaseMessagingException {

        // given
        Long recipientId = 1L;
        String token = "valid-fcm-token";

        FcmToken fcmToken = mock(FcmToken.class);

        when(fcmToken.getToken()).thenReturn(token);

        when(fcmTokenRepository.findAllByUser_Id(recipientId))
                .thenReturn(List.of(fcmToken));

        FirebaseMessagingException exception =
                mock(FirebaseMessagingException.class);

        when(exception.getMessagingErrorCode())
                .thenReturn(MessagingErrorCode.UNAVAILABLE);

        when(firebaseMessaging.send(any(Message.class)))
                .thenThrow(exception);

        // when
        fcmPushService.sendPush(
                recipientId,
                "새로운 알림",
                "누군가 회원님을 팔로우했습니다."
        );

        // then
        verify(firebaseMessaging, times(1))
                .send(any(Message.class));

        verifyNoInteractions(fcmTokenCleanupService);
    }
}