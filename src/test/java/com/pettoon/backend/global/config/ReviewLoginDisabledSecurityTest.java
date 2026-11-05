package com.pettoon.backend.global.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 환경변수(REVIEW_LOGIN_ID, REVIEW_LOGIN_PASSWORD)가 없으면 검수 로그인은 꺼져 있고, 어떤 값을 보내도 401이다.
@ActiveProfiles("test")
@SpringBootTest
class ReviewLoginDisabledSecurityTest {

    @Autowired private WebApplicationContext context;
    @Autowired private FilterChainProxy securityFilterChain;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();
    }

    @Test
    void 설정이_없으면_어떤_값을_보내도_401이다() throws Exception {
        mockMvc.perform(post("/api/auth/review-login")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"loginId\":\"a\",\"password\":\"b\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2011));
    }
}
