package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.GenerationCreateRequest;
import com.pettoon.backend.domain.webtoon.dto.GenerationCreateResponse;
import com.pettoon.backend.domain.webtoon.dto.GenerationDetailResponse;
import com.pettoon.backend.domain.webtoon.dto.GenerationStatusResponse;
import com.pettoon.backend.domain.webtoon.dto.RevisionType;
import com.pettoon.backend.domain.webtoon.service.GenerationCancelService;
import com.pettoon.backend.domain.webtoon.dto.RevisionChoice;
import com.pettoon.backend.domain.webtoon.dto.RevisionSelectResponse;
import com.pettoon.backend.domain.webtoon.service.RevisionSelectService;
import com.pettoon.backend.domain.webtoon.service.RevisionService;
import com.pettoon.backend.domain.webtoon.service.GenerationQueryService;
import com.pettoon.backend.domain.webtoon.service.GenerationService;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class GenerationControllerTest {

    private static final Long USER_ID = 1L;
    private static final String VALID_BODY = "{\"prompt\":\"산책\",\"style\":\"LINE_ART\","
            + "\"sourceImageKeys\":[\"dev/a.jpg\",\"dev/b.jpg\",\"dev/c.jpg\"]}";

    @Mock
    private GenerationService generationService;

    @Mock
    private GenerationQueryService generationQueryService;

    @Mock
    private GenerationCancelService generationCancelService;

    @Mock
    private RevisionService revisionService;

    @Mock
    private RevisionSelectService revisionSelectService;

    @InjectMocks
    private GenerationController controller;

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
    void 생성을_시작하면_generationId와_남은_횟수를_돌려준다() throws Exception {
        when(generationService.create(any(), any()))
                .thenReturn(new GenerationCreateResponse(77L, "PROCESSING", 1, 14));

        mockMvc.perform(post("/api/webtoon-generations").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generationId").value(77))
                .andExpect(jsonPath("$.data.status").value("PROCESSING"))
                .andExpect(jsonPath("$.data.remainingToday").value(1))
                .andExpect(jsonPath("$.data.remainingThisMonth").value(14));
    }

    @Test
    void 재생성이면_바꿀_만화_ID를_서비스에_넘긴다() throws Exception {
        when(generationService.create(any(), any()))
                .thenReturn(new GenerationCreateResponse(78L, "PROCESSING", 0, 13));

        mockMvc.perform(post("/api/webtoon-generations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"style\":\"LINE_ART\",\"sourceImageKeys\":[\"dev/a.jpg\",\"dev/b.jpg\",\"dev/c.jpg\"],"
                                + "\"replaceWebtoonId\":30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generationId").value(78));

        ArgumentCaptor<GenerationCreateRequest> sent = ArgumentCaptor.forClass(GenerationCreateRequest.class);
        verify(generationService).create(org.mockito.ArgumentMatchers.eq(USER_ID), sent.capture());
        assertThat(sent.getValue().replaceWebtoonId()).isEqualTo(30L);
    }

    @Test
    void 시험용_그림체_문구를_서비스에_넘긴다() throws Exception {
        when(generationService.create(any(), any()))
                .thenReturn(new GenerationCreateResponse(79L, "PROCESSING", 1, 19));

        mockMvc.perform(post("/api/webtoon-generations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"style\":\"LINE_ART\",\"sourceImageKeys\":[\"dev/a.jpg\",\"dev/b.jpg\",\"dev/c.jpg\"],"
                                + "\"testPrompt\":\"Designer style.\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<GenerationCreateRequest> sent = ArgumentCaptor.forClass(GenerationCreateRequest.class);
        verify(generationService).create(org.mockito.ArgumentMatchers.eq(USER_ID), sent.capture());
        assertThat(sent.getValue().testPrompt()).isEqualTo("Designer style.");
    }

    @Test
    void 생성_상태를_조회한다() throws Exception {
        when(generationQueryService.getDetail(USER_ID, 6L)).thenReturn(new GenerationDetailResponse(
                6L, "SUCCEEDED", null, "산책", List.of("https://signed/1", "https://signed/2", "https://signed/3"), null,
                "CREATE", null, null, null, List.of("https://signed/s1", "https://signed/s2", "https://signed/s3")));

        mockMvc.perform(get("/api/webtoon-generations/6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generationId").value(6))
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.data.prompt").value("산책"))
                .andExpect(jsonPath("$.data.cuts.length()").value(3))
                .andExpect(jsonPath("$.data.cuts[0]").value("https://signed/1"))
                .andExpect(jsonPath("$.data.kind").value("CREATE"))
                .andExpect(jsonPath("$.data.sourceImageUrls.length()").value(3))
                .andExpect(jsonPath("$.data.sourceImageUrls[0]").value("https://signed/s1"));
    }

    @Test
    void 수정_건을_조회하면_원래_건과_고친_컷과_수정_전_컷을_함께_돌려준다() throws Exception {
        when(generationQueryService.getDetail(USER_ID, 55L)).thenReturn(new GenerationDetailResponse(
                55L, "SUCCEEDED", null, "창밖을 봐요", List.of("https://signed/1", "https://signed/r2", "https://signed/3"),
                null, "REVISION", 6L, 2, "https://signed/2", List.of()));

        mockMvc.perform(get("/api/webtoon-generations/55"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("REVISION"))
                .andExpect(jsonPath("$.data.parentGenerationId").value(6))
                .andExpect(jsonPath("$.data.targetCut").value(2))
                .andExpect(jsonPath("$.data.cuts[1]").value("https://signed/r2"))
                .andExpect(jsonPath("$.data.beforeCut").value("https://signed/2"));
    }

    @Test
    void 컷_수정을_요청하면_새_generationId와_남은_횟수를_돌려준다() throws Exception {
        when(revisionService.create(org.mockito.ArgumentMatchers.eq(USER_ID), org.mockito.ArgumentMatchers.eq(6L),
                org.mockito.ArgumentMatchers.any()))
                .thenReturn(new GenerationCreateResponse(55L, "PROCESSING", 1, 14));

        mockMvc.perform(post("/api/webtoon-generations/6/revisions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"revisionType\":\"SOURCE_IMAGE\",\"cutIndex\":2,\"prompt\":\"창밖을 봐요\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generationId").value(55))
                .andExpect(jsonPath("$.data.status").value("PROCESSING"))
                .andExpect(jsonPath("$.data.remainingToday").value(1));

        org.mockito.ArgumentCaptor<com.pettoon.backend.domain.webtoon.dto.RevisionCreateRequest> sent =
                org.mockito.ArgumentCaptor.forClass(com.pettoon.backend.domain.webtoon.dto.RevisionCreateRequest.class);
        org.mockito.Mockito.verify(revisionService).create(org.mockito.ArgumentMatchers.eq(USER_ID),
                org.mockito.ArgumentMatchers.eq(6L), sent.capture());
        org.assertj.core.api.Assertions.assertThat(sent.getValue().revisionType()).isEqualTo(RevisionType.SOURCE_IMAGE);
        org.assertj.core.api.Assertions.assertThat(sent.getValue().cutIndex()).isEqualTo(2);
    }

    @Test
    void 컷_수정_요청이_잘못되면_400이다() throws Exception {
        String[] bodies = {
                "{}",
                "{\"cutIndex\":2,\"prompt\":\"x\"}",
                "{\"revisionType\":\"SOURCE_IMAGE\",\"prompt\":\"x\"}",
                "{\"revisionType\":\"SOURCE_IMAGE\",\"cutIndex\":0,\"prompt\":\"x\"}",
                "{\"revisionType\":\"SOURCE_IMAGE\",\"cutIndex\":4,\"prompt\":\"x\"}",
                "{\"revisionType\":\"SOURCE_IMAGE\",\"cutIndex\":2,\"prompt\":\"" + "가".repeat(101) + "\"}",
                "{\"revisionType\":\"NOPE\",\"cutIndex\":2,\"prompt\":\"x\"}",
        };
        for (String body : bodies) {
            mockMvc.perform(post("/api/webtoon-generations/6/revisions").contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(revisionService);
    }

    @Test
    void 원본_이미지_변경_수정은_설명을_비우거나_빼도_서비스로_넘어간다() throws Exception {
        String[] bodies = {
                "{\"revisionType\":\"SOURCE_IMAGE\",\"cutIndex\":2,\"prompt\":\"  \"}",
                "{\"revisionType\":\"SOURCE_IMAGE\",\"cutIndex\":2,\"prompt\":\"\"}",
                "{\"revisionType\":\"SOURCE_IMAGE\",\"cutIndex\":2}",
        };
        for (String body : bodies) {
            mockMvc.perform(post("/api/webtoon-generations/6/revisions").contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk());
        }
        verify(revisionService, org.mockito.Mockito.times(3)).create(
                org.mockito.ArgumentMatchers.eq(USER_ID), org.mockito.ArgumentMatchers.eq(6L),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void 이미_수정한_생성_건은_409이다() throws Exception {
        when(revisionService.create(org.mockito.ArgumentMatchers.eq(USER_ID), org.mockito.ArgumentMatchers.eq(6L),
                org.mockito.ArgumentMatchers.any()))
                .thenThrow(new CustomException(CustomErrorCode.REVISION_ALREADY_USED));

        mockMvc.perform(post("/api/webtoon-generations/6/revisions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"revisionType\":\"COMPLETED_RESULT\",\"cutIndex\":1,\"prompt\":\"x\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(4017));
    }

    @Test
    void 수정_결과를_선택하면_원래_생성_건과_선택을_돌려준다() throws Exception {
        when(revisionSelectService.select(USER_ID, 55L, RevisionChoice.AFTER))
                .thenReturn(new RevisionSelectResponse(6L, RevisionChoice.AFTER, null));

        mockMvc.perform(post("/api/webtoon-generations/55/select").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"use\":\"AFTER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generationId").value(6))
                .andExpect(jsonPath("$.data.use").value("AFTER"))
                .andExpect(jsonPath("$.data.webtoon").doesNotExist());
    }

    @Test
    void 선택_요청이_잘못되면_400이고_반대_선택은_409이다() throws Exception {
        for (String body : new String[] {"{}", "{\"use\":\"NOPE\"}", "{\"use\":null}"}) {
            mockMvc.perform(post("/api/webtoon-generations/55/select").contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(revisionSelectService);

        when(revisionSelectService.select(USER_ID, 55L, RevisionChoice.BEFORE))
                .thenThrow(new CustomException(CustomErrorCode.REVISION_ALREADY_SELECTED));
        mockMvc.perform(post("/api/webtoon-generations/55/select").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"use\":\"BEFORE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(4019));
    }

    @Test
    void 생성을_중단하면_CANCELED를_돌려주고_끝난_건은_409이다() throws Exception {
        when(generationCancelService.cancel(USER_ID, 6L)).thenReturn(new GenerationStatusResponse(6L, "CANCELED"));
        when(generationCancelService.cancel(USER_ID, 7L))
                .thenThrow(new CustomException(CustomErrorCode.GENERATION_NOT_CANCELABLE));

        mockMvc.perform(post("/api/webtoon-generations/6/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"));
        mockMvc.perform(post("/api/webtoon-generations/7/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(4012));
    }

    @Test
    void 남의_생성_내역은_404이다() throws Exception {
        when(generationQueryService.getDetail(USER_ID, 99L))
                .thenThrow(new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));

        mockMvc.perform(get("/api/webtoon-generations/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(4011));
    }

    @Test
    void 사진이_3장이_아니거나_그림체가_없거나_설명이_너무_길면_400이다() throws Exception {
        String[] bodies = {
                "{\"style\":\"LINE_ART\",\"sourceImageKeys\":[\"a\",\"b\"]}",
                "{\"style\":\"LINE_ART\",\"sourceImageKeys\":[\"a\",\"b\",\"c\",\"d\"]}",
                "{\"style\":\"LINE_ART\"}",
                "{\"sourceImageKeys\":[\"a\",\"b\",\"c\"]}",
                "{\"style\":\"  \",\"sourceImageKeys\":[\"a\",\"b\",\"c\"]}",
                "{\"style\":\"LINE_ART\",\"sourceImageKeys\":[\"a\",\"\",\"c\"]}",
                "{\"style\":\"LINE_ART\",\"prompt\":\"" + "가".repeat(101) + "\",\"sourceImageKeys\":[\"a\",\"b\",\"c\"]}",
                "{\"style\":\"" + "S".repeat(31) + "\",\"sourceImageKeys\":[\"a\",\"b\",\"c\"]}",
                "{\"style\":\"LINE_ART\",\"sourceImageKeys\":[\"a\",\"b\",\"c\"],\"replaceWebtoonId\":0}",
                "{\"style\":\"LINE_ART\",\"sourceImageKeys\":[\"a\",\"b\",\"c\"],\"testPrompt\":\"" + "p".repeat(8001) + "\"}",
        };

        for (String body : bodies) {
            mockMvc.perform(post("/api/webtoon-generations").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        verifyNoInteractions(generationService);
    }

    @Test
    void 동물_사진이_아니면_422와_문제_컷_번호를_돌려준다() throws Exception {
        when(generationService.create(any(), any())).thenThrow(
                new CustomException(CustomErrorCode.NOT_ANIMAL_PHOTO, Map.of("invalidCuts", List.of(2))));

        mockMvc.perform(post("/api/webtoon-generations").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(4002))
                .andExpect(jsonPath("$.data.invalidCuts[0]").value(2));
    }

    @Test
    void 한도를_넘으면_429이고_하루와_월은_코드가_다르다() throws Exception {
        when(generationService.create(any(), any()))
                .thenThrow(new CustomException(CustomErrorCode.DAILY_LIMIT_EXCEEDED))
                .thenThrow(new CustomException(CustomErrorCode.MONTHLY_LIMIT_EXCEEDED));

        mockMvc.perform(post("/api/webtoon-generations").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(4003));
        mockMvc.perform(post("/api/webtoon-generations").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(4004));
    }
}
