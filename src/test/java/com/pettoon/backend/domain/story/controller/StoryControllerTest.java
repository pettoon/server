package com.pettoon.backend.domain.story.controller;

import com.pettoon.backend.domain.story.dto.StoryBulkDeleteResponse;
import com.pettoon.backend.domain.story.dto.StoryCreateResponse;
import com.pettoon.backend.domain.story.dto.StoryDetailResponse;
import com.pettoon.backend.domain.story.dto.StoryLikeResponse;
import com.pettoon.backend.domain.story.dto.StoryListItemResponse;
import com.pettoon.backend.domain.story.dto.StoryListResponse;
import com.pettoon.backend.domain.story.dto.StoryUpdateRequest;
import com.pettoon.backend.domain.story.dto.StoryUpdateResponse;
import com.pettoon.backend.domain.story.service.StoryFeedService;
import com.pettoon.backend.domain.story.service.StoryLikeService;
import com.pettoon.backend.domain.story.service.StoryManageService;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class StoryControllerTest {

    private static final Long USER_ID = 1L;

    @Mock
    private StoryManageService storyManageService;

    @Mock
    private StoryFeedService storyFeedService;

    @Mock
    private StoryLikeService storyLikeService;

    @InjectMocks
    private StoryController controller;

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
    void 스토리를_등록하면_storyId와_웹툰_이미지를_돌려준다() throws Exception {
        when(storyManageService.create(eq(USER_ID), any()))
                .thenReturn(new StoryCreateResponse(25L, 12L, "https://signed/m", "PUBLIC", "2026-10-28T14:30:00"));

        mockMvc.perform(post("/api/stories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"webtoonId\":12,\"originalImageKeys\":[\"dev/story-original/1/a.jpg\"],"
                                + "\"content\":\"공원에서 놀았어요\",\"visibility\":\"PUBLIC\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.storyId").value(25))
                .andExpect(jsonPath("$.data.webtoonId").value(12))
                .andExpect(jsonPath("$.data.imageUrl").value("https://signed/m"))
                .andExpect(jsonPath("$.data.createdAt").value("2026-10-28T14:30:00"));
    }

    @Test
    void 등록_요청이_잘못되면_400이다() throws Exception {
        String keys4 = "[\"a\",\"b\",\"c\",\"d\"]";
        String[] bodies = {
                "{}",
                "{\"content\":\"글\"}",
                "{\"webtoonId\":12,\"content\":\"" + "가".repeat(101) + "\"}",
                "{\"webtoonId\":12,\"originalImageKeys\":" + keys4 + "}",
                "{\"webtoonId\":12,\"originalImageKeys\":[\"\"]}",
        };
        for (String body : bodies) {
            mockMvc.perform(post("/api/stories").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(storyManageService);
    }

    @Test
    void 상세를_조회한다() throws Exception {
        when(storyManageService.getDetail(USER_ID, 25L)).thenReturn(new StoryDetailResponse(25L, 12L,
                "https://signed/m", List.of("https://signed/a"), "내용", "FRIENDS", "2026-10-28T14:30:00",
                "2026-10-28T15:00:00"));

        mockMvc.perform(get("/api/stories/25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.webtoonId").value(12))
                .andExpect(jsonPath("$.data.originalImageUrls[0]").value("https://signed/a"))
                .andExpect(jsonPath("$.data.visibility").value("FRIENDS"));
    }

    @Test
    void 내_스토리가_아니면_404이다() throws Exception {
        when(storyManageService.getDetail(USER_ID, 99L)).thenThrow(new CustomException(CustomErrorCode.STORY_NOT_FOUND));

        mockMvc.perform(get("/api/stories/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(6001));
    }

    @Test
    void 수정은_보낸_항목만_서비스에_전달한다() throws Exception {
        when(storyManageService.update(eq(USER_ID), eq(25L), any())).thenReturn(new StoryUpdateResponse(25L, 12L,
                "https://signed/m", List.of(), "새 글", "PUBLIC", "2026-10-28T15:00:00"));

        mockMvc.perform(patch("/api/stories/25").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"새 글\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("새 글"))
                .andExpect(jsonPath("$.data.updatedAt").value("2026-10-28T15:00:00"));

        ArgumentCaptor<StoryUpdateRequest> sent = ArgumentCaptor.forClass(StoryUpdateRequest.class);
        verify(storyManageService).update(eq(USER_ID), eq(25L), sent.capture());
        assertThat(sent.getValue().content()).isEqualTo("새 글");
        assertThat(sent.getValue().webtoonId()).isNull();
        assertThat(sent.getValue().originalImageKeys()).isNull();
        assertThat(sent.getValue().visibility()).isNull();
    }

    @Test
    void 수정_요청이_잘못되면_400이다() throws Exception {
        for (String body : new String[] {"{\"content\":\"" + "가".repeat(101) + "\"}",
                "{\"originalImageKeys\":[\"a\",\"b\",\"c\",\"d\"]}"}) {
            mockMvc.perform(patch("/api/stories/25").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(storyManageService);
    }

    @Test
    void 스토리를_삭제한다() throws Exception {
        mockMvc.perform(delete("/api/stories/25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(storyManageService).delete(USER_ID, 25L);
    }

    @Test
    void 내_스토리가_아니면_삭제도_404이다() throws Exception {
        doThrow(new CustomException(CustomErrorCode.STORY_NOT_FOUND)).when(storyManageService).delete(USER_ID, 99L);

        mockMvc.perform(delete("/api/stories/99")).andExpect(status().isNotFound());
    }

    @Test
    void 여러_개를_한꺼번에_삭제한다() throws Exception {
        when(storyManageService.deleteMany(USER_ID, List.of(25L, 26L))).thenReturn(new StoryBulkDeleteResponse(2));

        mockMvc.perform(post("/api/stories/bulk-delete").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"storyIds\":[25,26]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deletedCount").value(2));
    }

    @Test
    void 일괄_삭제_요청이_비었거나_너무_많거나_잘못되면_400이다() throws Exception {
        String hundredOne = IntStream.rangeClosed(1, 101).mapToObj(String::valueOf).collect(Collectors.joining(","));
        for (String body : new String[] {"{}", "{\"storyIds\":[]}", "{\"storyIds\":[1,null]}",
                "{\"storyIds\":[" + hundredOne + "]}"}) {
            mockMvc.perform(post("/api/stories/bulk-delete").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(storyManageService);
    }

    @Test
    void 일괄_삭제에_남의_스토리가_섞이면_404이다() throws Exception {
        when(storyManageService.deleteMany(USER_ID, List.of(25L, 99L)))
                .thenThrow(new CustomException(CustomErrorCode.STORY_NOT_FOUND));

        mockMvc.perform(post("/api/stories/bulk-delete").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"storyIds\":[25,99]}"))
                .andExpect(status().isNotFound());
    }

    private static StoryListResponse feedPage() {
        return new StoryListResponse(List.of(new StoryListItemResponse(30L, 100L, "초코", "https://signed/p",
                "https://signed/w", "내용", 24, 5, true, "2026-10-28T14:30:05")), true, 30L);
    }

    @Test
    void 전체_스토리_목록을_조회한다() throws Exception {
        when(storyFeedService.getPublicFeed(USER_ID, 40L, 5)).thenReturn(feedPage());

        mockMvc.perform(get("/api/stories").param("cursor", "40").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stories[0].storyId").value(30))
                .andExpect(jsonPath("$.data.stories[0].petName").value("초코"))
                .andExpect(jsonPath("$.data.stories[0].likeCount").value(24))
                .andExpect(jsonPath("$.data.stories[0].commentCount").value(5))
                .andExpect(jsonPath("$.data.stories[0].isLiked").value(true))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value(30));
    }

    @Test
    void 파라미터_없이_조회하면_커서와_크기를_비워_서비스에_넘긴다() throws Exception {
        when(storyFeedService.getPublicFeed(USER_ID, null, null)).thenReturn(feedPage());

        mockMvc.perform(get("/api/stories")).andExpect(status().isOk());

        verify(storyFeedService).getPublicFeed(USER_ID, null, null);
    }

    @Test
    void 친구_스토리_목록을_조회한다() throws Exception {
        when(storyFeedService.getFriendFeed(USER_ID, null, 10)).thenReturn(feedPage());

        mockMvc.perform(get("/api/stories/friends").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stories[0].storyId").value(30));
    }

    @Test
    void 크기가_범위를_벗어나면_400이다() throws Exception {
        when(storyFeedService.getPublicFeed(USER_ID, null, 0))
                .thenThrow(new CustomException(CustomErrorCode.INVALID_INPUT, "size는 1~50이어야 합니다."));

        mockMvc.perform(get("/api/stories").param("size", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void 스토리에_좋아요를_누른다() throws Exception {
        when(storyLikeService.like(USER_ID, 25L)).thenReturn(new StoryLikeResponse(25L, 24, true));

        mockMvc.perform(post("/api/stories/25/likes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.storyId").value(25))
                .andExpect(jsonPath("$.data.likeCount").value(24))
                .andExpect(jsonPath("$.data.isLiked").value(true));
    }

    @Test
    void 볼_수_없는_스토리에_좋아요를_누르면_404이다() throws Exception {
        when(storyLikeService.like(USER_ID, 99L)).thenThrow(new CustomException(CustomErrorCode.STORY_NOT_FOUND));

        mockMvc.perform(post("/api/stories/99/likes"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(6001));
    }

    @Test
    void 스토리_좋아요를_취소한다() throws Exception {
        when(storyLikeService.unlike(USER_ID, 25L)).thenReturn(new StoryLikeResponse(25L, 23, false));

        mockMvc.perform(delete("/api/stories/25/likes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likeCount").value(23))
                .andExpect(jsonPath("$.data.isLiked").value(false));
    }
}
