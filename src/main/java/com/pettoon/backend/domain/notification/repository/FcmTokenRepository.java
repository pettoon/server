package com.pettoon.backend.domain.notification.repository;

import com.pettoon.backend.domain.notification.entity.FcmToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FcmTokenRepository extends JpaRepository<FcmToken, Long> {

    // 회원탈퇴 시 모든 FCM 토큰 삭제
    void deleteByUser_Id(Long userId);

    // 사용자와 기기 ID로 기존 토큰 조회
    Optional<FcmToken> findByUser_IdAndDeviceId(Long userId, String deviceId);

    // 동일한 FCM 토큰이 다른 기기에 등록되어 있는지 확인
    Optional<FcmToken> findByToken(String token);

    // 사용자와 기기 ID로 FCM 토큰 삭제
    void deleteByUser_IdAndDeviceId(Long userId, String deviceId);

    // 사용자의 모든 FCM 토큰 조회 (푸시 알림 발송용)
    List<FcmToken> findAllByUser_Id(Long userId);

    // 만료되거나 유효하지 않은 FCM 토큰 삭제
    void deleteByToken(String token);
}