package com.pettoon.backend.domain.notification.service;

import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FcmTokenCleanupService {

    private final FcmTokenRepository fcmTokenRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deleteInvalidToken(String token) {
        fcmTokenRepository.deleteByToken(token);
    }
}