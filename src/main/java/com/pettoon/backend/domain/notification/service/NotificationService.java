package com.pettoon.backend.domain.notification.service;

import com.pettoon.backend.domain.notification.dto.NotificationListResponse;
import com.pettoon.backend.domain.notification.dto.NotificationResponse;
import com.pettoon.backend.domain.notification.entity.Notification;
import com.pettoon.backend.domain.notification.repository.NotificationRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.global.storage.StorageService;
import lombok.RequiredArgsConstructor;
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
                                pet.getProfileImageKey()
                        );
                    }

                    return new NotificationResponse(
                            notification.getId(),
                            notification.getType(),
                            actorId,
                            notification.getActor().getNickname(),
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
}