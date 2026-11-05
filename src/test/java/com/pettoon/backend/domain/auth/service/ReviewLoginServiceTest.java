package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.ReviewLoginRequest;
import com.pettoon.backend.domain.auth.dto.TokenResponse;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.jwt.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewLoginServiceTest {

    private static final String LOGIN_ID = "play-review-test";
    private static final String PASSWORD = "test-password-not-real";

    @Mock private UserRepository userRepository;
    @Mock private PetRepository petRepository;
    @Mock private JwtTokenProvider jwtTokenProvider;

    private MutableClock clock;
    private ReviewLoginService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-11-05T00:00:00Z"));
        service = serviceWith(new ReviewLoginProperties(LOGIN_ID, PASSWORD));
    }

    private ReviewLoginService serviceWith(ReviewLoginProperties properties) {
        return new ReviewLoginService(properties, userRepository, petRepository, jwtTokenProvider, clock, 1209600000L);
    }

    private static ReviewLoginRequest request(String loginId, String password) {
        return new ReviewLoginRequest(loginId, password);
    }

    private void assertFails(ReviewLoginService target, ReviewLoginRequest request, CustomErrorCode code) {
        assertThatThrownBy(() -> target.login(request))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(code));
    }

    @Test
    void 맞는_아이디와_비밀번호이면_검수_사용자를_만들고_JWT를_발급한다() {
        when(userRepository.findByKakaoId(-1L)).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 99L);
            return saved;
        });
        when(petRepository.existsByUserId(99L)).thenReturn(false);
        when(jwtTokenProvider.createAccessToken(99L)).thenReturn("access");
        when(jwtTokenProvider.createRefreshToken(99L)).thenReturn("refresh");

        TokenResponse response = service.login(request(LOGIN_ID, PASSWORD));

        assertThat(response.accessToken()).isEqualTo("access");
        assertThat(response.refreshToken()).isEqualTo("refresh");

        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(user.capture());
        assertThat(user.getValue().getKakaoId()).isEqualTo(-1L);
        assertThat(user.getValue().getTermsAgreedAt()).isNotNull();
        assertThat(user.getValue().getPrivacyAgreedAt()).isNotNull();
        assertThat(user.getValue().getAgeAgreedAt()).isNotNull();
        // 재발급(reissue)이 되도록 리프레시 토큰의 해시를 저장한다
        assertThat(user.getValue().getRefreshTokenHash()).hasSize(64);
        assertThat(user.getValue().getRefreshTokenExpiresAt()).isNotNull();
        verify(petRepository).save(any(Pet.class));
    }

    @Test
    void 이미_만든_검수_사용자와_반려동물은_다시_만들지_않는다() {
        User existing = User.create(-1L, "Review User", null);
        ReflectionTestUtils.setField(existing, "id", 99L);
        when(userRepository.findByKakaoId(-1L)).thenReturn(Optional.of(existing));
        when(petRepository.existsByUserId(99L)).thenReturn(true);
        when(jwtTokenProvider.createAccessToken(99L)).thenReturn("access");
        when(jwtTokenProvider.createRefreshToken(99L)).thenReturn("refresh");

        service.login(request(LOGIN_ID, PASSWORD));

        verify(userRepository, never()).save(any());
        verify(petRepository, never()).save(any());
    }

    @Test
    void 아이디나_비밀번호가_틀리면_401이고_토큰을_만들지_않는다() {
        assertFails(service, request("wrong", PASSWORD), CustomErrorCode.INVALID_REVIEW_LOGIN);
        assertFails(service, request(LOGIN_ID, "wrong"), CustomErrorCode.INVALID_REVIEW_LOGIN);
        assertFails(service, request("wrong", "wrong"), CustomErrorCode.INVALID_REVIEW_LOGIN);

        verifyNoInteractions(userRepository, petRepository, jwtTokenProvider);
    }

    @Test
    void 설정이_없으면_맞는_값을_보내도_틀린_자격과_같은_401이다() {
        for (ReviewLoginProperties off : new ReviewLoginProperties[] {
                new ReviewLoginProperties("", ""),
                new ReviewLoginProperties(null, null),
                new ReviewLoginProperties(LOGIN_ID, ""),
                new ReviewLoginProperties("", PASSWORD)}) {
            assertThat(off.enabled()).isFalse();
            assertFails(serviceWith(off), request(LOGIN_ID, PASSWORD), CustomErrorCode.INVALID_REVIEW_LOGIN);
        }

        verifyNoInteractions(userRepository, petRepository, jwtTokenProvider);
    }

    @Test
    void 틀린_시도가_10분에_10번을_넘으면_맞는_자격도_429로_막고_10분이_지나면_풀린다() {
        for (int i = 0; i < ReviewLoginService.MAX_FAILURES; i++) {
            assertFails(service, request("wrong", "wrong"), CustomErrorCode.INVALID_REVIEW_LOGIN);
        }

        assertFails(service, request("wrong", "wrong"), CustomErrorCode.RATE_LIMITED);
        assertFails(service, request(LOGIN_ID, PASSWORD), CustomErrorCode.RATE_LIMITED);
        verifyNoInteractions(userRepository);

        clock.advanceSeconds(10 * 60 + 1);
        User existing = User.create(-1L, "Review User", null);
        ReflectionTestUtils.setField(existing, "id", 99L);
        when(userRepository.findByKakaoId(-1L)).thenReturn(Optional.of(existing));
        when(petRepository.existsByUserId(99L)).thenReturn(true);
        when(jwtTokenProvider.createAccessToken(99L)).thenReturn("access");
        when(jwtTokenProvider.createRefreshToken(99L)).thenReturn("refresh");

        assertThat(service.login(request(LOGIN_ID, PASSWORD)).accessToken()).isEqualTo("access");
    }

    @Test
    void 성공한_로그인은_실패_횟수에_들지_않는다() {
        User existing = User.create(-1L, "Review User", null);
        ReflectionTestUtils.setField(existing, "id", 99L);
        when(userRepository.findByKakaoId(-1L)).thenReturn(Optional.of(existing));
        when(petRepository.existsByUserId(99L)).thenReturn(true);
        when(jwtTokenProvider.createAccessToken(99L)).thenReturn("access");
        when(jwtTokenProvider.createRefreshToken(99L)).thenReturn("refresh");

        for (int i = 0; i < ReviewLoginService.MAX_FAILURES * 2; i++) {
            service.login(request(LOGIN_ID, PASSWORD));
        }
        // 성공을 아무리 해도 막히지 않고, 틀린 시도 한도도 그대로 남아 있다
        assertFails(service, request("wrong", "wrong"), CustomErrorCode.INVALID_REVIEW_LOGIN);
    }

    /** 시험에서 시간을 앞으로 돌리는 시계 */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advanceSeconds(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
