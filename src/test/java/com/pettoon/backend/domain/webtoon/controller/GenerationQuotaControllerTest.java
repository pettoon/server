package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.GenerationQuotaResponse;
import com.pettoon.backend.domain.webtoon.dto.QuotaWindowResponse;
import com.pettoon.backend.domain.webtoon.service.GenerationQuotaService;
import com.pettoon.backend.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class GenerationQuotaControllerTest {

    private static final Long USER_ID = 1L;

    @Mock
    private GenerationQuotaService generationQuotaService;

    @InjectMocks
    private GenerationQuotaController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 하루와_월_한도를_돌려준다() throws Exception {
        when(generationQuotaService.getQuota(USER_ID)).thenReturn(new GenerationQuotaResponse(
                new QuotaWindowResponse(2, 1, 1, "2026-10-29T00:00:00+09:00"),
                new QuotaWindowResponse(20, 7, 13, "2026-11-01T00:00:00+09:00")));

        mockMvc.perform(get("/api/users/me/generation-quota"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.daily.limit").value(2))
                .andExpect(jsonPath("$.data.daily.used").value(1))
                .andExpect(jsonPath("$.data.daily.remaining").value(1))
                .andExpect(jsonPath("$.data.daily.resetAt").value("2026-10-29T00:00:00+09:00"))
                .andExpect(jsonPath("$.data.monthly.limit").value(20))
                .andExpect(jsonPath("$.data.monthly.remaining").value(13));
    }
}
