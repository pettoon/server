
package com.pettoon.backend.domain.notification.event;

import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.service.FcmPushService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class NotificationEventIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private FcmPushService fcmPushService;

    @Test
    void 트랜잭션_커밋후_FCM_푸시를_발송한다() {

        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다.",
                        NotificationType.FOLLOW,
                        null,
                        3L
                );

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {

            eventPublisher.publishEvent(event);

            // 커밋 전에는 발송되지 않아야 한다.
            verifyNoInteractions(fcmPushService);
        });

        // 커밋 후 발송되어야 한다.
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
    void 트랜잭션_롤백시_FCM_푸시를_발송하지_않는다() {

        NotificationCreatedEvent event =
                new NotificationCreatedEvent(
                        1L,
                        "새로운 팔로우",
                        "누군가 회원님을 팔로우했습니다.",
                        NotificationType.FOLLOW,
                        null,
                        3L
                );

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {

            eventPublisher.publishEvent(event);

            // 트랜잭션 롤백
            status.setRollbackOnly();
        });

        // 롤백되었으므로 FCM 발송 X
        verifyNoInteractions(fcmPushService);
    }
}
