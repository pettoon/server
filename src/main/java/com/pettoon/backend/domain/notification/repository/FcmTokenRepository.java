package com.pettoon.backend.domain.notification.repository;

import com.pettoon.backend.domain.notification.entity.FcmToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FcmTokenRepository extends JpaRepository<FcmToken, Long> {

    void deleteByUser_Id(Long userId);
}