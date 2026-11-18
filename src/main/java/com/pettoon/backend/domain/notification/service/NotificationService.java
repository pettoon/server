package com.pettoon.backend.domain.notification.service;

import com.pettoon.backend.domain.notification.dto.NotificationListResponse;
import com.pettoon.backend.domain.notification.dto.NotificationResponse;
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
import com.pettoon.backend.global.storage.ThumbnailKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final PetRepository petRepository;
    private final StorageService storageService;
    private final NotificationSettingRepository notificationSettingRepository;
    private final ApplicationEventPublisher eventPublisher;

    public NotificationListResponse getNotifications(
            Long userId,
            Long cursor,
            Integer size
    ) {
        int pageSize = size == null ? 20 : Math.max(1, Math.min(size, 100));

        List<Notification> notifications =
                notificationRepository.findMyNotifications(
                        userId,
                        cursor,
                        PageRequest.of(0, pageSize + 1)
                );

        boolean hasNext = notifications.size() > pageSize;

        List<Notification> page = hasNext
                ? notifications.subList(0, pageSize)
                : notifications;

        List<Long> actorIds = page.stream()
                .map(notification -> notification.getActor().getId())
                .distinct()
                .toList();

        Map<Long, Pet> petMap = petRepository.findByUserIdIn(actorIds)
                .stream()
                .collect(Collectors.toMap(
                        pet -> pet.getUser().getId(),
                        Function.identity()
                ));

        List<NotificationResponse> responses = page.stream()
                .map(notification -> {
                    Long actorId = notification.getActor().getId();
                    Pet pet = petMap.get(actorId);

                    String profileImageUrl = null;

                    if (pet != null
                            && pet.getProfileImageKey() != null
                            && !pet.getProfileImageKey().isBlank()) {
                        profileImageUrl = storageService.presignGet(
                                ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));
                    }

                    String actorName = pet != null
                            ? pet.getName()
                            : notification.getActor().getNickname();

                    return new NotificationResponse(
                            notification.getId(),
                            notification.getType(),
                            actorId,
                            actorName,
                            profileImageUrl,
                            notification.getTitle(),
                            notification.getBody(),
                            notification.getStory() == null
                                    ? null
                                    : notification.getStory().getId(),
                            notification.getCreatedAt()
                    );
                })
                .toList();

        Long nextCursor = hasNext
                ? page.get(page.size() - 1).getId()
                : null;

        return new NotificationListResponse(
                responses,
                hasNext,
                nextCursor
        );
    }

    @Transactional
    public void createNotification(
            User recipient,
            User actor,
            Story story,
            NotificationType type,
            String commentContent
    ) {
        // 본인 활동은 알림 생성하지 않음
        if (recipient.getId().equals(actor.getId())) {
            return;
        }

        // 수신자의 알림 설정 조회
        NotificationSetting setting = notificationSettingRepository
                .findByUser_Id(recipient.getId())
                .orElse(null);

        // 알림 설정 확인
        if (setting != null) {
            boolean enabled = switch (type) {
                case LIKE -> setting.isLikeEnabled();
                case COMMENT -> setting.isCommentEnabled();
                case FOLLOW -> setting.isFollowEnabled();
            };

            if (!enabled) {
                return;
            }
        }

        // 알림 발신자의 반려동물 이름 조회
        String actorName = petRepository.findByUserIdIn(List.of(actor.getId()))
                .stream()
                .findFirst()
                .map(Pet::getName)
                .orElseGet(actor::getNickname);

        // 알림 생성 및 저장
        Notification notification = Notification.create(
                recipient,
                actor,
                story,
                type,
                commentContent,
                actorName
        );

        notificationRepository.save(notification);

        // 알림 생성 이벤트 발행
        eventPublisher.publishEvent(
                new NotificationCreatedEvent(
                        recipient.getId(),
                        notification.getTitle(),
                        notification.getBody(),
                        type,
                        story == null ? null : story.getId(),
                        actor.getId()
                )
        );
    }
}