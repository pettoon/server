package com.pettoon.backend.domain.notification.service;

import com.pettoon.backend.domain.notification.dto.FcmTokenRegisterRequest;
import com.pettoon.backend.domain.notification.entity.FcmToken;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FcmTokenService {

    private final FcmTokenRepository fcmTokenRepository;
    private final UserRepository userRepository;

    @Transactional
    public void register(Long userId, FcmTokenRegisterRequest request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.USER_NOT_FOUND));

        String token = request.token();
        String deviceId = request.deviceId();

        // 동일한 토큰이 다른 사용자 또는 기기에 등록되어 있다면 삭제
        fcmTokenRepository.findByToken(token)
                .filter(existing ->
                        !existing.getUser().getId().equals(userId)
                                || !existing.getDeviceId().equals(deviceId)
                )
                .ifPresent(fcmTokenRepository::delete);

        // 삭제 SQL을 먼저 실행해 UNIQUE 충돌 방지
        fcmTokenRepository.flush();

        // 동일 사용자 + 기기라면 갱신, 없으면 신규 등록
        fcmTokenRepository.findByUser_IdAndDeviceId(userId, deviceId)
                .ifPresentOrElse(
                        existing -> existing.updateToken(token),
                        () -> fcmTokenRepository.save(
                                FcmToken.create(user, token, deviceId)
                        )
                );
    }

    @Transactional
    public void delete(Long userId, String deviceId) {

        fcmTokenRepository.deleteByUser_IdAndDeviceId(userId, deviceId);
    }
}