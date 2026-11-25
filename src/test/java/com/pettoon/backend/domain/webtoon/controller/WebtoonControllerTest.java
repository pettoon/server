package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.CalendarDayResponse;
import com.pettoon.backend.domain.webtoon.dto.FavoriteResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryItemResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryScope;
import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonItemResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonSaveResponse;
import com.pettoon.backend.domain.webtoon.service.WebtoonDeleteService;
import com.pettoon.backend.domain.webtoon.service.WebtoonSaveService;
import com.pettoon.backend.domain.webtoon.service.WebtoonService;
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
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class WebtoonControllerTest {

    private static final Long USER_ID = 1L;

    @Mock
    private WebtoonService webtoonService;

    @Mock
    private WebtoonSaveService webtoonSaveService;

    @Mock
    private WebtoonDeleteService webtoonDeleteService;

    @InjectMocks
    private WebtoonController webtoonController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // 로그인한 사용자 ID(Long)가 @AuthenticationPrincipal로 들어오도록 맞춘다
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));

        mockMvc = MockMvcBuilders.standaloneSetup(webtoonController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 만화를_삭제한다() throws Exception {
        mockMvc.perform(delete("/api/webtoons/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(webtoonDeleteService).delete(USER_ID, 5L);
    }

    @Test
    void 내_만화가_아니면_삭제도_404이다() throws Exception {
        org.mockito.Mockito.doThrow(new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND))
                .when(webtoonDeleteService).delete(USER_ID, 99L);

        mockMvc.perform(delete("/api/webtoons/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.WEBTOON_NOT_FOUND.getCode()));
    }

    @Test
    void 일기를_저장하면_만화를_돌려준다() throws Exception {
        when(webtoonSaveService.save(org.mockito.ArgumentMatchers.eq(USER_ID), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new WebtoonSaveResponse(31L, 6L, "https://signed/m", "오늘", List.of("HAPPY"),
                        List.of("행복"), LocalDate.of(2026, 10, 28), false));

        mockMvc.perform(post("/api/webtoons").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"generationId\":6,\"content\":\"오늘\",\"tags\":[\"HAPPY\"],\"replaceExisting\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(31))
                .andExpect(jsonPath("$.data.generationId").value(6))
                .andExpect(jsonPath("$.data.hashtags[0]").value("HAPPY"))
                .andExpect(jsonPath("$.data.hashtagNames[0]").value("행복"))
                .andExpect(jsonPath("$.data.recordDate").value("2026-10-28"))
                .andExpect(jsonPath("$.data.isFavorite").value(false));
    }

    @Test
    void 일기_저장_요청이_잘못되면_400이다() throws Exception {
        String[] bodies = {
                "{}",
                "{\"content\":\"글\"}",
                "{\"generationId\":6,\"content\":\"" + "가".repeat(101) + "\"}",
                "{\"generationId\":6,\"tags\":[\"\"]}",
                "{\"generationId\":6,\"tags\":[" + "\"T\",".repeat(20) + "\"T\"]}",
        };
        for (String body : bodies) {
            mockMvc.perform(post("/api/webtoons").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(webtoonSaveService);
    }

    @Test
    void 같은_날짜의_만화가_있으면_409와_연결된_스토리_수를_돌려준다() throws Exception {
        when(webtoonSaveService.save(org.mockito.ArgumentMatchers.eq(USER_ID), org.mockito.ArgumentMatchers.any()))
                .thenThrow(new CustomException(CustomErrorCode.WEBTOON_ALREADY_EXISTS,
                        java.util.Map.of("recordDate", "2026-10-28", "linkedStoryCount", 2)));

        mockMvc.perform(post("/api/webtoons").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"generationId\":6}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(4015))
                .andExpect(jsonPath("$.data.linkedStoryCount").value(2))
                .andExpect(jsonPath("$.data.recordDate").value("2026-10-28"));
    }

    @Test
    void 갤러리는_파라미터를_생략하면_전체_첫_페이지_20개로_조회한다() throws Exception {
        when(webtoonService.getGallery(USER_ID, GalleryScope.ALL, null, null, 20))
                .thenReturn(new GalleryResponse(
                        List.of(new GalleryItemResponse(
                                3L, "https://signed/t.png", LocalDate.of(2026, 10, 15), List.of("HAPPY"), List.of("행복"), true)),
                        "2026-10-15", 24L));

        mockMvc.perform(get("/api/webtoons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(3))
                .andExpect(jsonPath("$.data.items[0].thumbnailUrl").value("https://signed/t.png"))
                .andExpect(jsonPath("$.data.items[0].isFavorite").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value("2026-10-15"))
                .andExpect(jsonPath("$.data.totalCount").value(24));
    }

    @Test
    void 갤러리는_범위_앨범_커서_개수를_그대로_서비스에_전달한다() throws Exception {
        when(webtoonService.getGallery(USER_ID, GalleryScope.FAVORITES, 3L, LocalDate.of(2026, 10, 20), 10))
                .thenReturn(new GalleryResponse(List.of(), null, 0L));

        mockMvc.perform(get("/api/webtoons")
                        .param("scope", "FAVORITES").param("albumId", "3")
                        .param("cursor", "2026-10-20").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nextCursor").doesNotExist());

        verify(webtoonService).getGallery(USER_ID, GalleryScope.FAVORITES, 3L, LocalDate.of(2026, 10, 20), 10);
    }

    @Test
    void 갤러리에서_범위나_커서_형식이_틀리면_400이다() throws Exception {
        mockMvc.perform(get("/api/webtoons").param("scope", "MINE"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/webtoons").param("cursor", "yesterday"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(webtoonService);
    }

    @Test
    void 즐겨찾기는_PUT으로_켜고_DELETE로_끈다() throws Exception {
        when(webtoonService.setFavorite(USER_ID, 5L, true)).thenReturn(new FavoriteResponse(true));
        when(webtoonService.setFavorite(USER_ID, 5L, false)).thenReturn(new FavoriteResponse(false));

        mockMvc.perform(put("/api/webtoons/5/favorite"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isFavorite").value(true));
        mockMvc.perform(delete("/api/webtoons/5/favorite"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isFavorite").value(false));
    }

    @Test
    void 날짜별_조회는_만화를_BaseResponse로_돌려준다() throws Exception {
        LocalDate date = LocalDate.of(2026, 10, 28);
        when(webtoonService.getByDate(USER_ID, date)).thenReturn(new WebtoonByDateResponse(
                new WebtoonItemResponse(10L, "https://signed/a.png", List.of("https://signed/c1", "https://signed/c2",
                        "https://signed/c3"), "문구", List.of("HAPPY"), List.of("행복"), date)));

        mockMvc.perform(get("/api/webtoons/by-date").param("date", "2026-10-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.webtoon.id").value(10))
                .andExpect(jsonPath("$.data.webtoon.imageUrl").value("https://signed/a.png"))
                .andExpect(jsonPath("$.data.webtoon.cuts.length()").value(3))
                .andExpect(jsonPath("$.data.webtoon.cuts[0]").value("https://signed/c1"))
                .andExpect(jsonPath("$.data.webtoon.tags[0]").value("HAPPY"))
                .andExpect(jsonPath("$.data.webtoon.tagNames[0]").value("행복"))
                .andExpect(jsonPath("$.data.webtoon.recordDate").value("2026-10-28"));
    }

    @Test
    void 날짜별_조회에서_만화가_없으면_webtoon이_null이다() throws Exception {
        LocalDate date = LocalDate.of(2026, 10, 1);
        when(webtoonService.getByDate(USER_ID, date)).thenReturn(new WebtoonByDateResponse(null));

        mockMvc.perform(get("/api/webtoons/by-date").param("date", "2026-10-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.webtoon").doesNotExist());
    }

    @Test
    void 날짜_형식이_틀리거나_빠지면_400이다() throws Exception {
        mockMvc.perform(get("/api/webtoons/by-date").param("date", "2026/10/28"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.INVALID_INPUT.getCode()));

        mockMvc.perform(get("/api/webtoons/by-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.INVALID_INPUT.getCode()));

        verifyNoInteractions(webtoonService);
    }

    @Test
    void 캘린더_조회는_날짜와_개수를_돌려준다() throws Exception {
        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 10, 31);
        when(webtoonService.getCalendar(USER_ID, from, to)).thenReturn(new WebtoonCalendarResponse(
                List.of(new CalendarDayResponse(
                        LocalDate.of(2026, 10, 15), 3L, "https://signed/t.png", "문구", List.of("HAPPY"), List.of("행복"))),
                6L, 24L));

        mockMvc.perform(get("/api/webtoons/calendar").param("from", "2026-10-01").param("to", "2026-10-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.days[0].date").value("2026-10-15"))
                .andExpect(jsonPath("$.data.days[0].webtoonId").value(3))
                .andExpect(jsonPath("$.data.days[0].thumbnailUrl").value("https://signed/t.png"))
                .andExpect(jsonPath("$.data.days[0].tagNames[0]").value("행복"))
                .andExpect(jsonPath("$.data.monthCount").value(6))
                .andExpect(jsonPath("$.data.totalCount").value(24));
    }

    @Test
    void 캘린더_조회에서_기간이_잘못되면_서비스의_오류가_그대로_400으로_나간다() throws Exception {
        LocalDate from = LocalDate.of(2026, 10, 10);
        LocalDate to = LocalDate.of(2026, 10, 9);
        when(webtoonService.getCalendar(USER_ID, from, to))
                .thenThrow(new CustomException(CustomErrorCode.INVALID_INPUT, "to는 from보다 같거나 늦어야 합니다."));

        mockMvc.perform(get("/api/webtoons/calendar").param("from", "2026-10-10").param("to", "2026-10-09"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("to는 from보다 같거나 늦어야 합니다."));
    }

    @Test
    void 상세_조회는_상세를_돌려주고_없으면_404이다() throws Exception {
        when(webtoonService.getDetail(USER_ID, 5L)).thenReturn(new WebtoonDetailResponse(
                5L, "https://signed/r.png", List.of("c1", "c2", "c3"), "문구", List.of("HAPPY"), List.of("행복"),
                LocalDate.of(2026, 10, 27), List.of("s1", "s2", "s3"), true, List.of(3L), 2L, 42L, true));
        when(webtoonService.getDetail(USER_ID, 99L))
                .thenThrow(new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND));

        mockMvc.perform(get("/api/webtoons/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.cuts.length()").value(3))
                .andExpect(jsonPath("$.data.tagNames[0]").value("행복"))
                .andExpect(jsonPath("$.data.isFavorite").value(true))
                .andExpect(jsonPath("$.data.albumIds[0]").value(3))
                .andExpect(jsonPath("$.data.linkedStoryCount").value(2))
                .andExpect(jsonPath("$.data.generationId").value(42))
                .andExpect(jsonPath("$.data.revisionUsed").value(true));

        mockMvc.perform(get("/api/webtoons/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.WEBTOON_NOT_FOUND.getCode()));
    }

    @Test
    void 일기_문구_수정은_본문의_content를_서비스에_전달한다() throws Exception {
        when(webtoonService.updateContent(USER_ID, 5L, "새 문구")).thenReturn(new WebtoonDetailResponse(
                5L, "https://signed/r.png", List.of(), "새 문구", List.of(), List.of(),
                LocalDate.of(2026, 10, 27), List.of(), false, List.of(), 0L, 42L, false));

        mockMvc.perform(patch("/api/webtoons/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"새 문구\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("새 문구"));

        verify(webtoonService).updateContent(USER_ID, 5L, "새 문구");
    }

    @Test
    void 일기_문구가_없거나_100자를_넘으면_400이다() throws Exception {
        mockMvc.perform(patch("/api/webtoons/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/webtoons/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"" + "가".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/webtoons/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("not json"))
                .andExpect(status().isBadRequest());

        verify(webtoonService, never()).updateContent(USER_ID, 5L, "");
    }
}
