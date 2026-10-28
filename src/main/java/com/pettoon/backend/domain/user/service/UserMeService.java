package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.dto.UserMeResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A-4 내 정보 조회. 앱 시작 분기(약관 동의, 반려동물 등록 여부)와 홈 인사말에 쓴다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserMeService {

    private final UserRepository userRepository;
    private final PetRepository petRepository;

    public UserMeResponse getMe(Long userId) {
        // 토큰은 유효한데 사용자가 없으면(탈퇴 등) 로그아웃(AuthService)과 같이 인증 오류로 돌려준다.
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.INVALID_ACCESS_TOKEN));

        boolean termsAgreed = user.getTermsAgreedAt() != null
                && user.getPrivacyAgreedAt() != null
                && user.getAgeAgreedAt() != null;

        return new UserMeResponse(user.getId(), user.getNickname(), termsAgreed, petRepository.existsByUserId(userId));
    }
}
