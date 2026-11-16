
package com.pettoon.backend.domain.notification.event;

import com.pettoon.backend.domain.notification.entity.NotificationType;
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

        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다.",
                        NotificationType.FOLLOW,
                        null,
                        3L
                );

        notificationEventListener.handleNotificationCreated(event);

        verify(fcmPushService, times(1))
                .sendPush(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다.",
                        NotificationType.FOLLOW,
                        null,
                        3L
                );
    }

    @Test
    void FCM_발송_실패해도_예외를_전파하지_않는다() {

        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다.",
                        NotificationType.FOLLOW,
                        null,
                        3L
                );

        doThrow(new RuntimeException("FCM 서버 오류"))
                .when(fcmPushService)
                .sendPush(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다.",
                        NotificationType.FOLLOW,
                        null,
                        3L
                );

        assertThatCode(() ->
                notificationEventListener.handleNotificationCreated(event)
        ).doesNotThrowAnyException();

        verify(fcmPushService, times(1))
                .sendPush(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다.",
                        NotificationType.FOLLOW,
                        null,
                        3L
                );
    }

    @Test
    void LIKE_이벤트의_storyId를_FCM에_전달한다() {

        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "좋아요 알림",
                        "회원님의 스토리를 좋아합니다.",
                        NotificationType.LIKE,
                        21L,
                        3L
                );

        notificationEventListener.handleNotificationCreated(event);

        verify(fcmPushService, times(1))
                .sendPush(
                        1L,
                        "좋아요 알림",
                        "회원님의 스토리를 좋아합니다.",
                        NotificationType.LIKE,
                        21L,
                        3L
                );
    }

    @Test
    void COMMENT_이벤트의_storyId를_FCM에_전달한다() {

        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "댓글 알림",
                        "새로운 댓글이 달렸습니다.",
                        NotificationType.COMMENT,
                        25L,
                        3L
                );

        notificationEventListener.handleNotificationCreated(event);

        verify(fcmPushService, times(1))
                .sendPush(
                        1L,
                        "댓글 알림",
                        "새로운 댓글이 달렸습니다.",
                        NotificationType.COMMENT,
                        25L,
                        3L
                );
    }
}
