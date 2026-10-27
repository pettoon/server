package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.CalendarDayResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonItemResponse;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class WebtoonControllerTest {

    private static final Long USER_ID = 1L;

    @Mock
    private WebtoonService webtoonService;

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
    void 날짜별_조회는_만화를_BaseResponse로_돌려준다() throws Exception {
        LocalDate date = LocalDate.of(2026, 10, 28);
        when(webtoonService.getByDate(USER_ID, date)).thenReturn(new WebtoonByDateResponse(
                new WebtoonItemResponse(10L, "https://signed/a.png", "문구", List.of("산책"), date)));

        mockMvc.perform(get("/api/webtoons/by-date").param("date", "2026-10-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.webtoon.id").value(10))
                .andExpect(jsonPath("$.data.webtoon.imageUrl").value("https://signed/a.png"))
                .andExpect(jsonPath("$.data.webtoon.tags[0]").value("산책"))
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
                        LocalDate.of(2026, 10, 15), 3L, "https://signed/t.png", "문구", List.of("행복"))),
                6L, 24L));

        mockMvc.perform(get("/api/webtoons/calendar").param("from", "2026-10-01").param("to", "2026-10-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.days[0].date").value("2026-10-15"))
                .andExpect(jsonPath("$.data.days[0].webtoonId").value(3))
                .andExpect(jsonPath("$.data.days[0].thumbnailUrl").value("https://signed/t.png"))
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
                5L, "https://signed/r.png", List.of("c1", "c2", "c3"), "문구", List.of("산책"),
                LocalDate.of(2026, 10, 27), List.of("s1", "s2", "s3"), true, List.of(3L), 2L));
        when(webtoonService.getDetail(USER_ID, 99L))
                .thenThrow(new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND));

        mockMvc.perform(get("/api/webtoons/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.cuts.length()").value(3))
                .andExpect(jsonPath("$.data.isFavorite").value(true))
                .andExpect(jsonPath("$.data.albumIds[0]").value(3))
                .andExpect(jsonPath("$.data.linkedStoryCount").value(2));

        mockMvc.perform(get("/api/webtoons/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.WEBTOON_NOT_FOUND.getCode()));
    }

    @Test
    void 일기_문구_수정은_본문의_content를_서비스에_전달한다() throws Exception {
        when(webtoonService.updateContent(USER_ID, 5L, "새 문구")).thenReturn(new WebtoonDetailResponse(
                5L, "https://signed/r.png", List.of(), "새 문구", List.of(),
                LocalDate.of(2026, 10, 27), List.of(), false, List.of(), 0L));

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
