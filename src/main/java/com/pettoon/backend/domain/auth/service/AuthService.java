
package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.KakaoLoginResponse;
import com.pettoon.backend.domain.auth.dto.KakaoUserInfoResponse;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final KakaoAuthService kakaoAuthService;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public KakaoLoginResponse loginWithKakao(String accessToken) {

        // 1. 카카오 Access Token으로 사용자 정보 조회
        KakaoUserInfoResponse kakaoUser =
                kakaoAuthService.getUserInfo(accessToken);

        // 2. 카카오 필수 사용자 정보 검증
        validateKakaoUserInfo(kakaoUser);

        // 3. Kakao Member ID로 기존 회원 여부 확인
        boolean registered = userRepository
                .findByKakaoId(kakaoUser.id())
                .isPresent();

        // 4. 로그인 결과 반환
        // JWT는 다음 이슈에서 구현
        return new KakaoLoginResponse(
                registered,
                kakaoUser.properties().nickname(),
                kakaoUser.kakaoAccount() != null
                        ? kakaoUser.kakaoAccount().email()
                        : null,
                null
        );
    }

    private void validateKakaoUserInfo(KakaoUserInfoResponse kakaoUser) {

        if (kakaoUser == null
                || kakaoUser.id() == null
                || kakaoUser.properties() == null
                || kakaoUser.properties().nickname() == null) {

            throw new CustomException(
                    CustomErrorCode.KAKAO_REQUIRED_INFO_MISSING
            );
        }
    }
}
