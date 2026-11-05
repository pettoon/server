package com.pettoon.backend.global.config;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 검수 로그인을 실제 보안 필터 체인과 H2로 끝까지 확인한다. 아이디·비밀번호는 시험용 가짜 값이다.
@ActiveProfiles("test")
@SpringBootTest
@TestPropertySource(properties = {
        "pettoon.review-login.login-id=play-review-test",
        "pettoon.review-login.password=test-password-not-real"})
class ReviewLoginSecurityTest {

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy securityFilterChain;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
    }

    private String body(String loginId, String password) {
        return "{\"loginId\":\"" + loginId + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void 토큰_없이_맞는_자격으로_로그인하면_토큰을_받고_그_토큰으로_API를_부르고_재발급도_된다() throws Exception {
        String response = mockMvc.perform(post("/api/auth/review-login")
                        .contentType(MediaType.APPLICATION_JSON).content(body("play-review-test", "test-password-not-real")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(response, "$.data.accessToken");
        String refresh = JsonPath.read(response, "$.data.refreshToken");
        assertThat(access).isNotBlank();

        mockMvc.perform(get("/api/common-codes").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.termsAgreed").value(true))
                .andExpect(jsonPath("$.data.hasPet").value(true));

        mockMvc.perform(post("/api/auth/reissue")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void 틀린_자격이면_401과_2011이다() throws Exception {
        mockMvc.perform(post("/api/auth/review-login")
                        .contentType(MediaType.APPLICATION_JSON).content(body("play-review-test", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2011));
    }

    @Test
    void 아이디나_비밀번호가_비어_있으면_400이다() throws Exception {
        mockMvc.perform(post("/api/auth/review-login")
                        .contentType(MediaType.APPLICATION_JSON).content(body("", "x")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/review-login")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
