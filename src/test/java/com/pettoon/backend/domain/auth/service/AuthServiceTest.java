
package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.KakaoLoginResponse;
import com.pettoon.backend.domain.auth.dto.KakaoUserInfoResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private KakaoAuthService kakaoAuthService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AuthService authService;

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
    }

    @Test
    void 기존_회원은_registered_true를_반환한다() {

        // given
        String accessToken = "test-access-token";
        Long kakaoId = 123456L;

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(kakaoId, "홍길동", "test@kakao.com");

        User user = mock(User.class);

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);
        when(userRepository.findByKakaoId(kakaoId))
                .thenReturn(Optional.of(user));

        // when
        KakaoLoginResponse response =
                authService.loginWithKakao(accessToken);

        // then
        assertThat(response.registered()).isTrue();
        assertThat(response.nickname()).isEqualTo("홍길동");
        assertThat(response.email()).isEqualTo("test@kakao.com");
        assertThat(response.token()).isNull();

        verify(userRepository).findByKakaoId(kakaoId);
    }

    @Test
    void 카카오_ID가_없으면_예외가_발생한다() {

        // given
        String accessToken = "test-access-token";

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(null, "홍길동", "test@kakao.com");

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);

        // when & then
        assertRequiredInfoMissing(accessToken);
        verifyNoInteractions(userRepository);
    }

    @Test
    void 카카오_닉네임이_없으면_예외가_발생한다() {

        // given
        String accessToken = "test-access-token";

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(123456L, null, "test@kakao.com");

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(kakaoUser);

        // when & then
        assertRequiredInfoMissing(accessToken);
        verifyNoInteractions(userRepository);
    }

    @Test
    void 카카오_사용자_응답이_null이면_예외가_발생한다() {

        // given
        String accessToken = "test-access-token";

        when(kakaoAuthService.getUserInfo(accessToken))
                .thenReturn(null);

        // when & then
        assertRequiredInfoMissing(accessToken);
        verifyNoInteractions(userRepository);
    }

    @Test
    void 이메일이_없어도_정상적으로_로그인한다() {

        // given
        String accessToken = "test-access-token";
        Long kakaoId = 123456L;

        KakaoUserInfoResponse kakaoUser =
                createKakaoUser(kakaoId, "홍길동", null);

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

    private void assertRequiredInfoMissing(String accessToken) {

        assertThatThrownBy(() ->
                authService.loginWithKakao(accessToken)
        )
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(
                                    CustomErrorCode.KAKAO_REQUIRED_INFO_MISSING
                            );
                });
    }
}
