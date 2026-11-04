
package com.pettoon.backend.global.jwt;

import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        String secret = "test-secret-key-for-jwt-token-validation-123456";

        jwtTokenProvider = new JwtTokenProvider(
                secret,
                3600000L,
                1209600000L
        );
    }

    @Test
    void Access_Token을_생성하고_UserId를_조회한다() {
        // given
        Long userId = 1L;

        // when
        String accessToken = jwtTokenProvider.createAccessToken(userId);

        // then
        assertThat(accessToken).isNotBlank();
        assertThat(jwtTokenProvider.getUserId(accessToken))
                .isEqualTo(userId);

        assertThatCode(() ->
                jwtTokenProvider.validateAccessToken(accessToken)
        ).doesNotThrowAnyException();
    }

    @Test
    void Refresh_Token을_생성하고_검증한다() {
        // given
        Long userId = 1L;

        // when
        String refreshToken = jwtTokenProvider.createRefreshToken(userId);

        // then
        assertThat(refreshToken).isNotBlank();
        assertThat(jwtTokenProvider.getUserId(refreshToken))
                .isEqualTo(userId);

        assertThatCode(() ->
                jwtTokenProvider.validateRefreshToken(refreshToken)
        ).doesNotThrowAnyException();
    }

    @Test
    void Refresh_Token을_Access_Token으로_사용하면_예외가_발생한다() {
        // given
        String refreshToken = jwtTokenProvider.createRefreshToken(1L);

        // when & then
        assertThatThrownBy(() ->
                jwtTokenProvider.validateAccessToken(refreshToken)
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 잘못된_Access_Token은_검증에_실패한다() {
        // when & then
        assertThatThrownBy(() ->
                jwtTokenProvider.validateAccessToken("invalid-token")
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 만료된_Access_Token은_검증에_실패한다() {
        // given
        JwtTokenProvider expiredProvider = new JwtTokenProvider(
                "test-secret-key-for-jwt-token-validation-123456",
                -1000L,
                1209600000L
        );

        String expiredToken = expiredProvider.createAccessToken(1L);

        // when & then
        assertThatThrownBy(() ->
                jwtTokenProvider.validateAccessToken(expiredToken)
        ).isInstanceOf(CustomException.class);
    }

}
