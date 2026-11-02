package com.pettoon.backend.global.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 로드밸런서 헬스체크는 토큰을 보내지 않으므로 /health는 인증 없이 열려 있어야 합니다. 실제 보안 필터 체인으로 확인합니다.
@ActiveProfiles("test")
@SpringBootTest
class HealthCheckSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private FilterChainProxy securityFilterChain;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(securityFilterChain)
                .build();
    }

    @Test
    void 토큰_없이_health를_호출하면_200이다() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk());
    }

    @Test
    void 다른_API는_토큰이_없으면_여전히_401이다() throws Exception {
        mockMvc.perform(get("/api/albums"))
                .andExpect(status().isUnauthorized());
    }
}
