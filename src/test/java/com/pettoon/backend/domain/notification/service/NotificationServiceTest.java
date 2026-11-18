
package com.pettoon.backend.domain.notification.service;

import com.pettoon.backend.domain.notification.entity.Notification;
import com.pettoon.backend.domain.notification.entity.NotificationSetting;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.event.NotificationCreatedEvent;
import com.pettoon.backend.domain.notification.repository.NotificationRepository;
import com.pettoon.backend.domain.notification.repository.NotificationSettingRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationSettingRepository notificationSettingRepository;

    @Mock
    private PetRepository petRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private NotificationService notificationService;

    private User recipient;
    private User actor;

    @BeforeEach
    void setUp() {
        recipient = mock(User.class);
        actor = mock(User.class);

        lenient().when(recipient.getId()).thenReturn(1L);
        lenient().when(actor.getId()).thenReturn(2L);
        lenient().when(actor.getNickname()).thenReturn("테스트사용자");
    }

    @Test
    void 팔로우_알림을_생성한다() {
        // given
        Pet pet = mock(Pet.class);

        when(pet.getName()).thenReturn("초코");

        when(petRepository.findByUserIdIn(List.of(actor.getId())))
                .thenReturn(List.of(pet));

        when(notificationSettingRepository.findByUser_Id(1L))
                .thenReturn(Optional.empty());

        // when
        notificationService.createNotification(
                recipient, actor, null, NotificationType.FOLLOW, null
        );

        // then
        Notification notification = captureNotification();

        assertThat(notification.getRecipient()).isEqualTo(recipient);
        assertThat(notification.getActor()).isEqualTo(actor);
        assertThat(notification.getType()).isEqualTo(NotificationType.FOLLOW);
        assertThat(notification.getStory()).isNull();

        // 이벤트 발행 검증
        ArgumentCaptor<NotificationCreatedEvent> eventCaptor =
                ArgumentCaptor.forClass(NotificationCreatedEvent.class);

        verify(eventPublisher, times(1))
                .publishEvent(eventCaptor.capture());

        NotificationCreatedEvent event = eventCaptor.getValue();

        assertThat(event.recipientId()).isEqualTo(1L);
        assertThat(event.title()).isEqualTo(notification.getTitle());
        assertThat(event.body()).isEqualTo(notification.getBody());
        assertThat(notification.getTitle())
                .isEqualTo("초코님이 날 팔로잉했어요");
    }

    @Test
    void 좋아요_알림을_생성한다() {
        // given
        Pet pet = mock(Pet.class);

        when(pet.getName()).thenReturn("초코");

        when(petRepository.findByUserIdIn(List.of(actor.getId())))
                .thenReturn(List.of(pet));
        Story story = mock(Story.class);

        when(notificationSettingRepository.findByUser_Id(1L))
                .thenReturn(Optional.empty());

        // when
        notificationService.createNotification(
                recipient, actor, story, NotificationType.LIKE, null
        );

        // then
        Notification notification = captureNotification();

        assertThat(notification.getType()).isEqualTo(NotificationType.LIKE);
        assertThat(notification.getStory()).isEqualTo(story);
        assertThat(notification.getBody())
                .isEqualTo("초코님이 내 게시글에 좋아요를 눌렀어요.");
    }

    @Test
    void 댓글_알림을_생성한다() {
        // given
        Pet pet = mock(Pet.class);

        when(pet.getName()).thenReturn("초코");

        when(petRepository.findByUserIdIn(List.of(actor.getId())))
                .thenReturn(List.of(pet));
        Story story = mock(Story.class);
        String content = "정말 귀여워요!";

        when(notificationSettingRepository.findByUser_Id(1L))
                .thenReturn(Optional.empty());

        // when
        notificationService.createNotification(
                recipient, actor, story, NotificationType.COMMENT, content
        );

        // then
        Notification notification = captureNotification();

        assertThat(notification.getType()).isEqualTo(NotificationType.COMMENT);
        assertThat(notification.getBody()).isEqualTo(content);
        assertThat(notification.getTitle())
                .isEqualTo("초코님이 내 게시글에 댓글을 남겼어요");
    }

    @Test
    void 본인_활동은_알림을_생성하지_않는다() {
        // when
        notificationService.createNotification(
                recipient, recipient, null, NotificationType.FOLLOW, null
        );

        // then
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(notificationSettingRepository);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void 팔로우_알림_설정이_꺼져있으면_생성하지_않는다() {
        // given
        NotificationSetting setting = mock(NotificationSetting.class);

        when(notificationSettingRepository.findByUser_Id(1L))
                .thenReturn(Optional.of(setting));

        when(setting.isFollowEnabled()).thenReturn(false);

        // when
        notificationService.createNotification(
                recipient, actor, null, NotificationType.FOLLOW, null
        );

        // then
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void 좋아요_알림_설정이_꺼져있으면_생성하지_않는다() {
        // given
        NotificationSetting setting = mock(NotificationSetting.class);

        when(notificationSettingRepository.findByUser_Id(1L))
                .thenReturn(Optional.of(setting));

        when(setting.isLikeEnabled()).thenReturn(false);

        // when
        notificationService.createNotification(
                recipient, actor, mock(Story.class), NotificationType.LIKE, null
        );

        // then
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void 댓글_알림_설정이_꺼져있으면_생성하지_않는다() {
        // given
        NotificationSetting setting = mock(NotificationSetting.class);

        when(notificationSettingRepository.findByUser_Id(1L))
                .thenReturn(Optional.of(setting));

        when(setting.isCommentEnabled()).thenReturn(false);

        // when
        notificationService.createNotification(
                recipient, actor, mock(Story.class),
                NotificationType.COMMENT, "댓글"
        );

        // then
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    private Notification captureNotification() {
        ArgumentCaptor<Notification> captor =
                ArgumentCaptor.forClass(Notification.class);

        verify(notificationRepository).save(captor.capture());

        return captor.getValue();
    }
}
