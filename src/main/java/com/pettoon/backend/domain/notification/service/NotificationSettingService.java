package com.pettoon.backend.domain.notification.service;

import com.pettoon.backend.domain.notification.dto.NotificationSettingResponse;
import com.pettoon.backend.domain.notification.dto.NotificationSettingUpdateRequest;
import com.pettoon.backend.domain.notification.entity.NotificationSetting;
import com.pettoon.backend.domain.notification.repository.NotificationSettingRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationSettingService {

    private final NotificationSettingRepository notificationSettingRepository;
    private final UserRepository userRepository;

    @Transactional
    public NotificationSettingResponse getSettings(Long userId) {

        NotificationSetting setting = notificationSettingRepository
                .findByUser_Id(userId)
                .orElseGet(() -> createDefaultSettings(userId));

        return NotificationSettingResponse.from(setting);
    }

    @Transactional
    public NotificationSettingResponse updateSettings(
            Long userId,
            NotificationSettingUpdateRequest request
    ) {

        NotificationSetting setting = notificationSettingRepository
                .findByUser_Id(userId)
                .orElseGet(() -> createDefaultSettings(userId));

        setting.update(
                request.likeEnabled(),
                request.commentEnabled(),
                request.followEnabled()
        );

        return NotificationSettingResponse.from(setting);
    }

    private NotificationSetting createDefaultSettings(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new CustomException(CustomErrorCode.USER_NOT_FOUND)
                );

        NotificationSetting setting = NotificationSetting.create(user);

        return notificationSettingRepository.save(setting);
    }
}