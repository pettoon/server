package com.pettoon.backend.domain.notification.repository;

import com.pettoon.backend.domain.notification.entity.NotificationSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationSettingRepository
        extends JpaRepository<NotificationSetting, Long> {

    Optional<NotificationSetting> findByUser_Id(Long userId);

    // 회원탈퇴 시 알림 설정 삭제
    void deleteByUser_Id(Long userId);
}