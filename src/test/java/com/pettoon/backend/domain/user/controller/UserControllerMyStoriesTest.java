package com.pettoon.backend.domain.user.controller;

import com.pettoon.backend.domain.story.service.StoryManageService;
import com.pettoon.backend.domain.user.dto.UserStoryItemResponse;
import com.pettoon.backend.domain.user.dto.UserStoryListResponse;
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

/** 스토리 관리 화면의 내 스토리 목록(J-2) */
@ExtendWith(MockitoExtension.class)
class UserControllerMyStoriesTest {

    private static final Long USER_ID = 2L;

    @Mock
    private StoryManageService storyManageService;

    @InjectMocks
    private UserController controller;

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
    void 파라미터를_서비스에_전달하고_목록과_다음_커서를_돌려준다() throws Exception {
        when(storyManageService.getMyStories(USER_ID, "LATEST", 30L, 3)).thenReturn(new UserStoryListResponse(
                List.of(new UserStoryItemResponse(29L, "https://signed/1", "PUBLIC", "2026-10-28T14:30:00")),
                true, 29L, 16L));

        mockMvc.perform(get("/api/users/me/stories").param("sort", "LATEST").param("cursor", "30").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stories[0].storyId").value(29))
                .andExpect(jsonPath("$.data.stories[0].visibility").value("PUBLIC"))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value(29))
                .andExpect(jsonPath("$.data.totalCount").value(16));
    }

    @Test
    void 파라미터를_생략하면_모두_null로_전달한다() throws Exception {
        when(storyManageService.getMyStories(USER_ID, null, null, null))
                .thenReturn(new UserStoryListResponse(List.of(), false, null, 0));

        mockMvc.perform(get("/api/users/me/stories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stories").isEmpty())
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 지원하지_않는_정렬이면_400이다() throws Exception {
        when(storyManageService.getMyStories(USER_ID, "OLDEST", null, null))
                .thenThrow(new CustomException(CustomErrorCode.INVALID_INPUT));

        mockMvc.perform(get("/api/users/me/stories").param("sort", "OLDEST")).andExpect(status().isBadRequest());
    }
}
