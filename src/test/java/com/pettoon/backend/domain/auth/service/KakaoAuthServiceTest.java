
package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.KakaoUserInfoResponse;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class KakaoAuthServiceTest {

    private MockRestServiceServer mockServer;
    private KakaoAuthService kakaoAuthService;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder();

        mockServer = MockRestServiceServer
                .bindTo(builder)
                .build();

        kakaoAuthService =
                new KakaoAuthService(builder.build());
    }

    @Test
    void 유효한_토큰이면_카카오_사용자_정보를_반환한다() {

        // given
        String accessToken = "valid-token";

        String responseBody = """
                {
                  "id": 123456,
                  "properties": {
                    "nickname": "홍길동"
                  },
                  "kakao_account": {
                    "email": "test@kakao.com"
                  }
                }
                """;

        mockServer.expect(requestTo(
                        "https://kapi.kakao.com/v2/user/me"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "Authorization", "Bearer " + accessToken))
                .andRespond(withSuccess(
                        responseBody, MediaType.APPLICATION_JSON));

        // when
        KakaoUserInfoResponse response =
                kakaoAuthService.getUserInfo(accessToken);

        // then
        assertThat(response.id()).isEqualTo(123456L);
        assertThat(response.properties().nickname())
                .isEqualTo("홍길동");
        assertThat(response.kakaoAccount().email())
                .isEqualTo("test@kakao.com");

        mockServer.verify();
    }

    @Test
    void 유효하지_않은_토큰이면_INVALID_KAKAO_TOKEN_예외가_발생한다() {

        // given
        mockServer.expect(requestTo(
                        "https://kapi.kakao.com/v2/user/me"))
                .andRespond(withUnauthorizedRequest());

        // when & then
        assertThatThrownBy(() ->
                kakaoAuthService.getUserInfo("invalid-token")
        )
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(CustomErrorCode.INVALID_KAKAO_TOKEN);
                });

        mockServer.verify();
    }

    @Test
    void 카카오_API_연결에_실패하면_KAKAO_API_ERROR_예외가_발생한다() {

        // given
        mockServer.expect(requestTo(
                        "https://kapi.kakao.com/v2/user/me"))
                .andRespond(request -> {
                    throw new java.io.IOException("Connection failed");
                });

        // when & then
        assertThatThrownBy(() ->
                kakaoAuthService.getUserInfo("test-token")
        )
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(CustomErrorCode.KAKAO_API_ERROR);
                });

        mockServer.verify();
    }
}
