package com.pettoon.backend.domain.album.controller;

import com.pettoon.backend.domain.album.dto.AlbumListResponse;
import com.pettoon.backend.domain.album.dto.AlbumResponse;
import com.pettoon.backend.domain.album.dto.AlbumWebtoonsResponse;
import com.pettoon.backend.domain.album.service.AlbumService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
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
class AlbumControllerTest {

    private static final Long USER_ID = 1L;

    @Mock
    private AlbumService albumService;

    @InjectMocks
    private AlbumController albumController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));

        mockMvc = MockMvcBuilders.standaloneSetup(albumController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 앨범_목록을_돌려준다() throws Exception {
        when(albumService.getAlbums(USER_ID)).thenReturn(new AlbumListResponse(
                124L, 12L, List.of(new AlbumResponse(3L, "집안세컷", "https://signed/c.png", 9L, 25L))));

        mockMvc.perform(get("/api/albums"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(124))
                .andExpect(jsonPath("$.data.favoriteCount").value(12))
                .andExpect(jsonPath("$.data.albums[0].name").value("집안세컷"))
                .andExpect(jsonPath("$.data.albums[0].count").value(25));
    }

    @Test
    void 앨범을_만들면_이름과_만화_목록을_서비스에_전달한다() throws Exception {
        when(albumService.create(USER_ID, "새 앨범", List.of(1L, 2L)))
                .thenReturn(new AlbumResponse(7L, "새 앨범", null, null, 2L));

        mockMvc.perform(post("/api/albums")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"새 앨범\",\"webtoonIds\":[1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.count").value(2));

        verify(albumService).create(USER_ID, "새 앨범", List.of(1L, 2L));
    }

    @Test
    void 앨범_이름이_비었거나_100자를_넘으면_400이다() throws Exception {
        mockMvc.perform(post("/api/albums").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/albums").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "가".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/albums/5").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(albumService);
    }

    @Test
    void 이름을_수정하고_앨범을_삭제한다() throws Exception {
        when(albumService.update(USER_ID, 5L, "새 이름", null))
                .thenReturn(new AlbumResponse(5L, "새 이름", null, null, 0L));

        mockMvc.perform(patch("/api/albums/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"새 이름\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("새 이름"));

        mockMvc.perform(delete("/api/albums/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(albumService).delete(USER_ID, 5L);
    }

    @Test
    void 표지로_지정할_만화를_서비스에_전달하고_표지_만화_ID를_돌려준다() throws Exception {
        when(albumService.update(USER_ID, 5L, null, 42L))
                .thenReturn(new AlbumResponse(5L, "앨범", "https://signed/c.png", 42L, 3L));

        mockMvc.perform(patch("/api/albums/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"coverWebtoonId\":42}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coverWebtoonId").value(42))
                .andExpect(jsonPath("$.data.coverImageUrl").value("https://signed/c.png"));
    }

    @Test
    void 앨범에_없는_만화를_표지로_고르면_400이다() throws Exception {
        when(albumService.update(USER_ID, 5L, null, 77L))
                .thenThrow(new CustomException(CustomErrorCode.WEBTOON_NOT_IN_ALBUM));

        mockMvc.perform(patch("/api/albums/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"coverWebtoonId\":77}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.WEBTOON_NOT_IN_ALBUM.getCode()));
    }

    @Test
    void 없는_앨범이면_404이다() throws Exception {
        when(albumService.update(USER_ID, 99L, "이름", null))
                .thenThrow(new CustomException(CustomErrorCode.ALBUM_NOT_FOUND));

        mockMvc.perform(patch("/api/albums/99").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"이름\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.ALBUM_NOT_FOUND.getCode()));
    }

    @Test
    void 담긴_만화를_목록으로_통째로_바꾼다() throws Exception {
        when(albumService.replaceWebtoons(USER_ID, 5L, List.of(2L, 3L))).thenReturn(new AlbumWebtoonsResponse(2L));

        mockMvc.perform(put("/api/albums/5/webtoons").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"webtoonIds\":[2,3]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2));

        // 목록이 없으면 잘못된 입력이고, 빈 목록은 모두 빼는 요청이다
        mockMvc.perform(put("/api/albums/5/webtoons").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        when(albumService.replaceWebtoons(USER_ID, 5L, List.of())).thenReturn(new AlbumWebtoonsResponse(0L));
        mockMvc.perform(put("/api/albums/5/webtoons").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"webtoonIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(0));

        verify(albumService, org.mockito.Mockito.never()).create(any(), any(), any());
    }
}
