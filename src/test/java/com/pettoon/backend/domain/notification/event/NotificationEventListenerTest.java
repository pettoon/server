package com.pettoon.backend.domain.notification.event;

import com.pettoon.backend.domain.notification.service.FcmPushService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private FcmPushService fcmPushService;

    @InjectMocks
    private NotificationEventListener notificationEventListener;

    @Test
    void 알림_이벤트를_수신하면_FCM_푸시를_발송한다() {

        // given
        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다."
                );

        // when
        notificationEventListener.handleNotificationCreated(event);

        // then
        verify(fcmPushService, times(1))
                .sendPush(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다."
                );
    }

    @Test
    void FCM_발송_실패해도_예외를_전파하지_않는다() {

        // given
        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다."
                );

        doThrow(new RuntimeException("FCM 서버 오류"))
                .when(fcmPushService)
                .sendPush(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다."
                );

        // when & then
        assertThatCode(() ->
                notificationEventListener.handleNotificationCreated(event)
        ).doesNotThrowAnyException();

        verify(fcmPushService, times(1))
                .sendPush(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다."
                );
    }
}