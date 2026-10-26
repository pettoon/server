
package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.KakaoLoginResponse;
import com.pettoon.backend.domain.auth.dto.KakaoUserInfoResponse;
import com.pettoon.backend.domain.auth.dto.TokenResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final KakaoAuthService kakaoAuthService;
    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    @Transactional
    public KakaoLoginResponse loginWithKakao(String accessToken) {

        // 1. 카카오 Access Token으로 사용자 정보 조회
        KakaoUserInfoResponse kakaoUser =
                kakaoAuthService.getUserInfo(accessToken);

        // 2. 카카오 필수 사용자 정보 검증
        validateKakaoUserInfo(kakaoUser);

        // 3. Kakao Member ID로 기존 회원 조회
        Optional<User> optionalUser =
                userRepository.findByKakaoId(kakaoUser.id());

        boolean registered = optionalUser.isPresent();

        TokenResponse tokenResponse = null;

        // 4. 기존 회원인 경우 JWT 발급 및 Refresh Token 저장
        if (registered) {
            User user = optionalUser.get();

            String jwtAccessToken =
                    jwtTokenProvider.createAccessToken(user.getId());

            String refreshToken =
                    jwtTokenProvider.createRefreshToken(user.getId());

            // 5. Refresh Token SHA-256 해시 생성
            String refreshTokenHash = hashToken(refreshToken);

            // 6. Refresh Token 만료 시간 계산
            LocalDateTime refreshTokenExpiresAt =
                    LocalDateTime.now().plusNanos(
                            refreshTokenExpiration * 1_000_000
                    );

            // 7. DB 저장 (JPA Dirty Checking)
            user.updateRefreshToken(
                    refreshTokenHash,
                    refreshTokenExpiresAt
            );

            tokenResponse = new TokenResponse(
                    jwtAccessToken,
                    refreshToken
            );
        }

        // 8. 로그인 결과 반환
        return new KakaoLoginResponse(
                registered,
                kakaoUser.properties().nickname(),
                kakaoUser.kakaoAccount() != null
                        ? kakaoUser.kakaoAccount().email()
                        : null,
                tokenResponse
        );
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new CustomException(
                    CustomErrorCode.INTERNAL_SERVER_ERROR
            );
        }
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
