
package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.*;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.jwt.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private KakaoAuthService kakaoAuthService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                authService,
                "refreshTokenExpiration",
                1209600000L
        );
    }

    @Test
    void 신규_회원은_registered_false를_반환한다() {

        // given
        String accessToken = "test-access-token";
        Long kakaoId = 123456L;

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(kakaoId, "홍길동", "test@kakao.com");

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);

        when(userRepository.findByKakaoId(kakaoId))
                .thenReturn(Optional.empty());

        // when
        KakaoLoginResponse response =
                authService.loginWithKakao(accessToken);

        // then
        assertThat(response.registered()).isFalse();
        assertThat(response.nickname()).isEqualTo("홍길동");
        assertThat(response.email()).isEqualTo("test@kakao.com");
        assertThat(response.token()).isNull();

        verify(userRepository).findByKakaoId(kakaoId);
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void 기존_회원은_JWT를_발급받는다() throws Exception {

        // given
        String accessToken = "test-access-token";
        Long kakaoId = 123456L;
        Long userId = 1L;

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(
                        kakaoId,
                        "홍길동",
                        "test@kakao.com"
                );

        User user = mock(User.class);

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);

        when(userRepository.findByKakaoId(kakaoId))
                .thenReturn(Optional.of(user));

        when(user.getId()).thenReturn(userId);

        when(jwtTokenProvider.createAccessToken(userId))
                .thenReturn("jwt-access-token");

        when(jwtTokenProvider.createRefreshToken(userId))
                .thenReturn("jwt-refresh-token");

        // when
        KakaoLoginResponse response =
                authService.loginWithKakao(accessToken);

        // then
        assertThat(response.registered()).isTrue();
        assertThat(response.nickname()).isEqualTo("홍길동");
        assertThat(response.email()).isEqualTo("test@kakao.com");

        // JWT 발급 검증
        assertThat(response.token()).isNotNull();

        assertThat(response.token().accessToken())
                .isEqualTo("jwt-access-token");

        assertThat(response.token().refreshToken())
                .isEqualTo("jwt-refresh-token");

        verify(jwtTokenProvider).createAccessToken(userId);
        verify(jwtTokenProvider).createRefreshToken(userId);

        // Refresh Token SHA-256 해시 검증
        byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(
                        "jwt-refresh-token"
                                .getBytes(StandardCharsets.UTF_8)
                );

        String expectedHash =
                HexFormat.of().formatHex(hash);

        verify(user).updateRefreshToken(
                eq(expectedHash),
                any(LocalDateTime.class)
        );
    }

    @Test
    void 카카오_ID가_없으면_예외가_발생한다() {

        // given
        String accessToken = "test-access-token";

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(
                        null,
                        "홍길동",
                        "test@kakao.com"
                );

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);

        // when & then
        assertRequiredInfoMissing(accessToken);

        verifyNoInteractions(
                userRepository,
                jwtTokenProvider
        );
    }

    @Test
    void 카카오_닉네임이_없으면_예외가_발생한다() {

        // given
        String accessToken = "test-access-token";

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(
                        123456L,
                        null,
                        "test@kakao.com"
                );

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);

        // when & then
        assertRequiredInfoMissing(accessToken);

        verifyNoInteractions(
                userRepository,
                jwtTokenProvider
        );
    }

    @Test
    void 카카오_사용자_응답이_null이면_예외가_발생한다() {

        // given
        String accessToken = "test-access-token";

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(null);

        // when & then
        assertRequiredInfoMissing(accessToken);

        verifyNoInteractions(
                userRepository,
                jwtTokenProvider
        );
    }

    @Test
    void 이메일이_없어도_정상적으로_로그인한다() {

        // given
        String accessToken = "test-access-token";
        Long kakaoId = 123456L;

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(
                        kakaoId,
                        "홍길동",
                        null
                );

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);

        when(userRepository.findByKakaoId(kakaoId))
                .thenReturn(Optional.empty());

        // when
        KakaoLoginResponse response =
                authService.loginWithKakao(accessToken);

        // then
        assertThat(response.registered()).isFalse();
        assertThat(response.nickname()).isEqualTo("홍길동");
        assertThat(response.email()).isNull();
        assertThat(response.token()).isNull();

        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void 신규_회원은_회원가입_후_JWT를_발급받는다() throws Exception {

        // given
        String kakaoAccessToken = "kakao-access-token";
        Long kakaoId = 123456L;
        Long userId = 1L;

        SignupRequest request = new SignupRequest(
                kakaoAccessToken,
                true,
                true,
                true
        );

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(kakaoId, "홍길동", "test@kakao.com");

        when(kakaoAuthService.getUserInfo(kakaoAccessToken))
                .thenReturn(kakaoUser);

        when(userRepository.findByKakaoId(kakaoId))
                .thenReturn(Optional.empty());

        // 실제 JPA 저장 후 ID가 생성되는 상황을 Mock으로 재현
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);

                    ReflectionTestUtils.setField(user, "id", userId);

                    return user;
                });

        when(jwtTokenProvider.createAccessToken(userId))
                .thenReturn("jwt-access-token");

        when(jwtTokenProvider.createRefreshToken(userId))
                .thenReturn("jwt-refresh-token");

        // when
        TokenResponse response = authService.signup(request);

        // then
        assertThat(response.accessToken())
                .isEqualTo("jwt-access-token");

        assertThat(response.refreshToken())
                .isEqualTo("jwt-refresh-token");

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();

        assertThat(savedUser.getKakaoId()).isEqualTo(kakaoId);
        assertThat(savedUser.getNickname()).isEqualTo("홍길동");
        assertThat(savedUser.getEmail()).isEqualTo("test@kakao.com");

        assertThat(savedUser.getAgeAgreedAt()).isNotNull();
        assertThat(savedUser.getTermsAgreedAt()).isNotNull();
        assertThat(savedUser.getPrivacyAgreedAt()).isNotNull();

        byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest("jwt-refresh-token".getBytes(StandardCharsets.UTF_8));

        String expectedHash = HexFormat.of().formatHex(hash);

        assertThat(savedUser.getRefreshTokenHash())
                .isEqualTo(expectedHash);

        assertThat(savedUser.getRefreshTokenExpiresAt())
                .isNotNull();

        verify(jwtTokenProvider).createAccessToken(userId);
        verify(jwtTokenProvider).createRefreshToken(userId);
    }

    @Test
    void 필수_약관에_동의하지_않으면_회원가입에_실패한다() {

        // given
        SignupRequest request = new SignupRequest(
                "kakao-access-token",
                true,
                false,
                true
        );

        // when & then
        assertThatThrownBy(() -> authService.signup(request))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.REQUIRED_AGREEMENT_MISSING
                            );
                });

        verifyNoInteractions(
                kakaoAuthService,
                userRepository,
                jwtTokenProvider
        );
    }

    @Test
    void 이미_가입된_사용자는_회원가입할_수_없다() {

        // given
        String kakaoAccessToken = "kakao-access-token";
        Long kakaoId = 123456L;

        SignupRequest request = new SignupRequest(
                kakaoAccessToken,
                true,
                true,
                true
        );

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(kakaoId, "홍길동", "test@kakao.com");

        when(kakaoAuthService.getUserInfo(kakaoAccessToken))
                .thenReturn(kakaoUser);

        when(userRepository.findByKakaoId(kakaoId))
                .thenReturn(Optional.of(mock(User.class)));

        // when & then
        assertThatThrownBy(() -> authService.signup(request))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.ALREADY_REGISTERED_USER
                            );
                });

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void 카카오_필수_정보가_없으면_회원가입에_실패한다() {

        // given
        String kakaoAccessToken = "kakao-access-token";

        SignupRequest request = new SignupRequest(
                kakaoAccessToken,
                true,
                true,
                true
        );

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(null, "홍길동", "test@kakao.com");

        when(kakaoAuthService.getUserInfo(kakaoAccessToken))
                .thenReturn(kakaoUser);

        // when & then
        assertThatThrownBy(() -> authService.signup(request))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.KAKAO_REQUIRED_INFO_MISSING
                            );
                });

        verifyNoInteractions(userRepository, jwtTokenProvider);
    }

    @Test
    void 유효한_Refresh_Token으로_새로운_JWT를_발급받는다() throws Exception {

        // given
        String oldRefreshToken = "old-refresh-token";
        String newAccessToken = "new-access-token";
        String newRefreshToken = "new-refresh-token";
        Long userId = 1L;

        TokenReissueRequest request =
                new TokenReissueRequest(oldRefreshToken);

        User user = User.create(
                123456L,
                "홍길동",
                "test@kakao.com"
        );

        ReflectionTestUtils.setField(user, "id", userId);

        String oldRefreshTokenHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(
                        oldRefreshToken.getBytes(StandardCharsets.UTF_8)
                )
        );

        user.updateRefreshToken(
                oldRefreshTokenHash,
                LocalDateTime.now().plusDays(14)
        );

        when(jwtTokenProvider.getUserId(oldRefreshToken))
                .thenReturn(userId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(jwtTokenProvider.createAccessToken(userId))
                .thenReturn(newAccessToken);

        when(jwtTokenProvider.createRefreshToken(userId))
                .thenReturn(newRefreshToken);

        // when
        TokenResponse response = authService.reissue(request);

        // then
        assertThat(response.accessToken())
                .isEqualTo(newAccessToken);

        assertThat(response.refreshToken())
                .isEqualTo(newRefreshToken);

        verify(jwtTokenProvider)
                .validateRefreshToken(oldRefreshToken);

        verify(jwtTokenProvider)
                .getUserId(oldRefreshToken);

        String newRefreshTokenHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(
                        newRefreshToken.getBytes(StandardCharsets.UTF_8)
                )
        );

        assertThat(user.getRefreshTokenHash())
                .isEqualTo(newRefreshTokenHash);

        assertThat(user.getRefreshTokenHash())
                .isNotEqualTo(oldRefreshTokenHash);

        assertThat(user.getRefreshTokenExpiresAt())
                .isAfter(LocalDateTime.now());
    }

    @Test
    void 만료된_Refresh_Token으로_재발급하면_예외가_발생한다() {

        // given
        String refreshToken = "expired-refresh-token";

        TokenReissueRequest request =
                new TokenReissueRequest(refreshToken);

        doThrow(new CustomException(
                CustomErrorCode.REFRESH_TOKEN_EXPIRED
        )).when(jwtTokenProvider)
                .validateRefreshToken(refreshToken);

        // when & then
        assertThatThrownBy(() -> authService.reissue(request))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {

                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.REFRESH_TOKEN_EXPIRED
                            );
                });

        verify(jwtTokenProvider)
                .validateRefreshToken(refreshToken);

        verify(jwtTokenProvider, never())
                .getUserId(any());

        verifyNoInteractions(userRepository);
    }

    @Test
    void DB에_저장된_Refresh_Token과_일치하지_않으면_재발급에_실패한다() {

        // given
        String refreshToken = "invalid-refresh-token";
        Long userId = 1L;

        TokenReissueRequest request =
                new TokenReissueRequest(refreshToken);

        User user = User.create(
                123456L,
                "홍길동",
                "test@kakao.com"
        );

        ReflectionTestUtils.setField(user, "id", userId);

        user.updateRefreshToken(
                "different-token-hash",
                LocalDateTime.now().plusDays(14)
        );

        when(jwtTokenProvider.getUserId(refreshToken))
                .thenReturn(userId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // when & then
        assertThatThrownBy(() -> authService.reissue(request))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {

                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.INVALID_REFRESH_TOKEN
                            );
                });

        verify(jwtTokenProvider)
                .validateRefreshToken(refreshToken);

        verify(jwtTokenProvider, never())
                .createAccessToken(any());

        verify(jwtTokenProvider, never())
                .createRefreshToken(any());
    }

    @Test
    void 존재하지_않는_사용자의_Refresh_Token은_재발급할_수_없다() {

        // given
        String refreshToken = "refresh-token";
        Long userId = 999L;

        TokenReissueRequest request =
                new TokenReissueRequest(refreshToken);

        when(jwtTokenProvider.getUserId(refreshToken))
                .thenReturn(userId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> authService.reissue(request))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {

                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.INVALID_REFRESH_TOKEN
                            );
                });

        verify(userRepository).findById(userId);

        verify(jwtTokenProvider, never())
                .createAccessToken(any());

        verify(jwtTokenProvider, never())
                .createRefreshToken(any());
    }

    @Test
    void 재발급_후_이전_Refresh_Token을_재사용하면_실패한다() throws Exception {

        // given
        String oldRefreshToken = "old-refresh-token";
        String newRefreshToken = "new-refresh-token";
        Long userId = 1L;

        TokenReissueRequest request =
                new TokenReissueRequest(oldRefreshToken);

        User user = User.create(
                123456L,
                "홍길동",
                "test@kakao.com"
        );

        ReflectionTestUtils.setField(user, "id", userId);

        String oldRefreshTokenHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(
                        oldRefreshToken.getBytes(StandardCharsets.UTF_8)
                )
        );

        user.updateRefreshToken(
                oldRefreshTokenHash,
                LocalDateTime.now().plusDays(14)
        );

        when(jwtTokenProvider.getUserId(oldRefreshToken))
                .thenReturn(userId);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(jwtTokenProvider.createAccessToken(userId))
                .thenReturn("new-access-token");

        when(jwtTokenProvider.createRefreshToken(userId))
                .thenReturn(newRefreshToken);

        // when: 첫 번째 재발급 성공
        TokenResponse response = authService.reissue(request);

        // then: 새로운 Refresh Token으로 교체되었는지 확인
        assertThat(response.refreshToken())
                .isEqualTo(newRefreshToken);

        assertThat(user.getRefreshTokenHash())
                .isNotEqualTo(oldRefreshTokenHash);

        // when & then: 이전 Refresh Token으로 다시 재발급 시도
        assertThatThrownBy(() -> authService.reissue(request))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {

                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.INVALID_REFRESH_TOKEN
                            );
                });

        // 첫 번째 요청에서만 JWT 발급
        verify(jwtTokenProvider, times(1))
                .createAccessToken(userId);

        verify(jwtTokenProvider, times(1))
                .createRefreshToken(userId);
    }

    @Test
    void 로그아웃하면_Refresh_Token_정보가_삭제된다() {

        // given
        Long userId = 1L;

        User user = User.create(
                123456L,
                "홍길동",
                "test@kakao.com"
        );

        user.updateRefreshToken(
                "stored-refresh-token-hash",
                LocalDateTime.now().plusDays(14)
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // when
        authService.logout(userId);

        // then
        assertThat(user.getRefreshTokenHash()).isNull();
        assertThat(user.getRefreshTokenExpiresAt()).isNull();

        verify(userRepository).findById(userId);
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void 존재하지_않는_사용자는_로그아웃할_수_없다() {

        // given
        Long userId = 999L;

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> authService.logout(userId))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {

                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.INVALID_ACCESS_TOKEN
                            );
                });

        verify(userRepository).findById(userId);
        verifyNoInteractions(jwtTokenProvider);
    }

    @Test
    void 이미_로그아웃한_사용자도_정상적으로_처리된다() {

        // given
        Long userId = 1L;

        User user = User.create(
                123456L,
                "홍길동",
                "test@kakao.com"
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // when
        authService.logout(userId);

        // then
        assertThat(user.getRefreshTokenHash()).isNull();
        assertThat(user.getRefreshTokenExpiresAt()).isNull();

        verify(userRepository).findById(userId);
    }

    private KakaoUserInfoResponse createKakaoUser(
            Long id,
            String nickname,
            String email
    ) {
        return new KakaoUserInfoResponse(
                id,
                new KakaoUserInfoResponse.Properties(nickname),
                new KakaoUserInfoResponse.KakaoAccount(email)
        );
    }

    private void assertRequiredInfoMissing(
            String accessToken
    ) {

        assertThatThrownBy(() ->
                authService.loginWithKakao(accessToken)
        )
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {

                    CustomException customException =
                            (CustomException) exception;

                    assertThat(
                            customException.getCustomErrorCode()
                    ).isEqualTo(
                            CustomErrorCode.KAKAO_REQUIRED_INFO_MISSING
                    );
                });
    }
}
