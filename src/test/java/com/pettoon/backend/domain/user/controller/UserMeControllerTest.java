package com.pettoon.backend.domain.user.controller;

import com.pettoon.backend.domain.user.dto.UserMeResponse;
import com.pettoon.backend.domain.user.service.UserMeService;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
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
class UserMeControllerTest {

    private static final Long USER_ID = 2L;

    @Mock
    private UserMeService userMeService;

    @InjectMocks
    private UserMeController controller;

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
    void 내_정보를_돌려준다() throws Exception {
        when(userMeService.getMe(USER_ID)).thenReturn(new UserMeResponse(2L, "코코 보호자", true, false));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.nickname").value("코코 보호자"))
                .andExpect(jsonPath("$.data.termsAgreed").value(true))
                .andExpect(jsonPath("$.data.hasPet").value(false));
    }

    @Test
    void 사용자가_없으면_401이다() throws Exception {
        when(userMeService.getMe(USER_ID)).thenThrow(new CustomException(CustomErrorCode.INVALID_ACCESS_TOKEN));

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.INVALID_ACCESS_TOKEN.getCode()));
    }
}
