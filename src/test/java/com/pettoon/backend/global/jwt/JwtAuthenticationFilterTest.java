
package com.pettoon.backend.global.jwt;

import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    private JwtTokenProvider jwtTokenProvider;
    private HandlerExceptionResolver handlerExceptionResolver;
    private JwtAuthenticationFilter jwtAuthenticationFilter;
    private UserRepository userRepository;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider(
                "test-secret-key-for-jwt-token-validation-123456",
                3600000L,
                1209600000L
        );

        handlerExceptionResolver = mock(HandlerExceptionResolver.class);
        userRepository = mock(UserRepository.class);

        // 테스트에서 1번 사용자가 존재한다고 가정
        when(userRepository.existsById(1L)).thenReturn(true);

        jwtAuthenticationFilter = new JwtAuthenticationFilter(
                jwtTokenProvider,
                handlerExceptionResolver,
                userRepository
        );

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        filterChain = mock(FilterChain.class);

        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 유효한_Access_Token이면_인증_정보가_등록된다() throws Exception {
        // given
        Long userId = 1L;
        String accessToken = jwtTokenProvider.createAccessToken(userId);

        when(request.getHeader("Authorization"))
                .thenReturn("Bearer " + accessToken);

        // when
        jwtAuthenticationFilter.doFilterInternal(
                request, response, filterChain
        );

        // then
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(userId);

        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .contains("ROLE_USER");

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void 토큰이_없으면_인증_정보를_등록하지_않는다() throws Exception {
        // given
        when(request.getHeader("Authorization"))
                .thenReturn(null);

        // when
        jwtAuthenticationFilter.doFilterInternal(
                request, response, filterChain
        );

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .isNull();

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void 잘못된_Access_Token이면_예외_처리기로_전달한다() throws Exception {
        // given
        when(request.getHeader("Authorization"))
                .thenReturn("Bearer invalid-token");

        // when
        jwtAuthenticationFilter.doFilterInternal(
                request, response, filterChain
        );

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .isNull();

        verify(handlerExceptionResolver).resolveException(
                eq(request),
                eq(response),
                isNull(),
                isA(CustomException.class)
        );

        verify(filterChain, never()).doFilter(
                any(), any()
        );
    }

    @Test
    void Refresh_Token으로는_인증할_수_없다() throws Exception {
        // given
        String refreshToken = jwtTokenProvider.createRefreshToken(1L);

        when(request.getHeader("Authorization"))
                .thenReturn("Bearer " + refreshToken);

        // when
        jwtAuthenticationFilter.doFilterInternal(
                request, response, filterChain
        );

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .isNull();

        verify(handlerExceptionResolver).resolveException(
                eq(request),
                eq(response),
                isNull(),
                isA(CustomException.class)
        );

        verify(filterChain, never()).doFilter(
                any(), any()
        );
    }

    @Test
    void 탈퇴한_사용자의_Access_Token은_인증할_수_없다() throws Exception {
        // given
        Long userId = 2L;
        String accessToken = jwtTokenProvider.createAccessToken(userId);

        // DB에 존재하지 않는 사용자
        when(userRepository.existsById(userId)).thenReturn(false);

        when(request.getHeader("Authorization"))
                .thenReturn("Bearer " + accessToken);

        // when
        jwtAuthenticationFilter.doFilterInternal(
                request, response, filterChain
        );

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication())
                .isNull();

        verify(userRepository).existsById(userId);

        // 404가 아니라 401이어야 앱이 토큰 재발급을 시도한다
        verify(handlerExceptionResolver).resolveException(
                eq(request),
                eq(response),
                isNull(),
                argThat(e -> e instanceof CustomException ce
                        && ce.getCustomErrorCode() == CustomErrorCode.INVALID_ACCESS_TOKEN)
        );

        verify(filterChain, never()).doFilter(
                any(), any()
        );
    }
}
