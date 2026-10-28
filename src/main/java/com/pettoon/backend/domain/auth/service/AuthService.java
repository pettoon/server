
package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.*;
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

    @Transactional
    public TokenResponse signup(SignupRequest request) {

        // 1. 필수 약관 동의 검증
        if (!Boolean.TRUE.equals(request.ageAgreed())
                || !Boolean.TRUE.equals(request.termsAgreed())
                || !Boolean.TRUE.equals(request.privacyAgreed())) {

            throw new CustomException(CustomErrorCode.REQUIRED_AGREEMENT_MISSING);
        }

        // 2. 카카오 Access Token으로 사용자 정보 조회
        KakaoUserInfoResponse kakaoUser =
                kakaoAuthService.getUserInfo(request.accessToken());

        // 3. 카카오 필수 사용자 정보 검증
        validateKakaoUserInfo(kakaoUser);

        // 4. 중복 가입 확인
        if (userRepository.findByKakaoId(kakaoUser.id()).isPresent()) {
            throw new CustomException(CustomErrorCode.ALREADY_REGISTERED_USER);
        }

        // 5. 이메일 조회 (카카오 동의 여부에 따라 null 가능)
        String email = kakaoUser.kakaoAccount() != null
                ? kakaoUser.kakaoAccount().email()
                : null;

        // 6. 신규 회원 생성
        User user = User.create(
                kakaoUser.id(),
                kakaoUser.properties().nickname(),
                email
        );

        // 7. DB 저장
        userRepository.save(user);

        // 8. JWT 발급
        String accessToken =
                jwtTokenProvider.createAccessToken(user.getId());

        String refreshToken =
                jwtTokenProvider.createRefreshToken(user.getId());

        // 9. Refresh Token 해시 및 만료 시간 저장
        String refreshTokenHash = hashToken(refreshToken);

        LocalDateTime refreshTokenExpiresAt =
                LocalDateTime.now().plusNanos(
                        refreshTokenExpiration * 1_000_000
                );

        user.updateRefreshToken(
                refreshTokenHash,
                refreshTokenExpiresAt
        );

        // 10. 발급된 토큰 반환
        return new TokenResponse(accessToken, refreshToken);
    }

    @Transactional
    public TokenResponse reissue(TokenReissueRequest request) {

        // 1. Refresh Token 추출
        String refreshToken = request.refreshToken();

        // 2. Refresh Token 유효성 및 만료 검증
        jwtTokenProvider.validateRefreshToken(refreshToken);

        // 3. Refresh Token에서 사용자 ID 추출
        Long userId;
        try {
            userId = jwtTokenProvider.getUserId(refreshToken);
        } catch (RuntimeException e) {
            throw new CustomException(CustomErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 4. 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.INVALID_REFRESH_TOKEN
                ));

        // 5. DB에 저장된 Refresh Token 검증
        String refreshTokenHash = hashToken(refreshToken);

        if (user.getRefreshTokenHash() == null
                || user.getRefreshTokenExpiresAt() == null
                || !user.getRefreshTokenHash().equals(refreshTokenHash)
                || !user.getRefreshTokenExpiresAt().isAfter(LocalDateTime.now())) {

            throw new CustomException(
                    CustomErrorCode.INVALID_REFRESH_TOKEN
            );
        }

        // 6. 새로운 JWT 발급
        String newAccessToken =
                jwtTokenProvider.createAccessToken(user.getId());

        String newRefreshToken =
                jwtTokenProvider.createRefreshToken(user.getId());

        // 7. 새로운 Refresh Token 해시 및 만료 시간 계산
        String newRefreshTokenHash = hashToken(newRefreshToken);

        LocalDateTime newRefreshTokenExpiresAt =
                LocalDateTime.now().plusNanos(
                        refreshTokenExpiration * 1_000_000
                );

        // 8. DB의 Refresh Token 정보 갱신
        user.updateRefreshToken(
                newRefreshTokenHash,
                newRefreshTokenExpiresAt
        );

        // 9. 새로운 JWT 반환
        return new TokenResponse(
                newAccessToken,
                newRefreshToken
        );
    }

    @Transactional
    public void logout(Long userId) {

        // 1. 로그인한 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.INVALID_ACCESS_TOKEN
                ));

        // 2. Refresh Token 정보 삭제
        user.clearRefreshToken();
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
