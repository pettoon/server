package com.pettoon.backend.domain.file.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pettoon.backend.domain.file.dto.FilePurpose;
import com.pettoon.backend.domain.file.dto.PresignedUrlResponse;
import com.pettoon.backend.domain.file.service.FileService;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.exception.GlobalExceptionHandler;
import java.util.List;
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

@ExtendWith(MockitoExtension.class)
class FileControllerTest {

    private static final Long USER_ID = 1L;

    @Mock
    private FileService fileService;

    @InjectMocks
    private FileController fileController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(USER_ID, null, List.of()));

        mockMvc = MockMvcBuilders.standaloneSetup(fileController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 업로드_주소와_fileKey를_돌려준다() throws Exception {
        when(fileService.createUploadUrl(USER_ID, FilePurpose.PET_PROFILE, "image/jpeg", 1_843_200L))
                .thenReturn(new PresignedUrlResponse("https://upload.example/put", "dev/pet-profile/1/a.jpg", 300));

        mockMvc.perform(post("/api/files/presigned-url")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purpose\":\"PET_PROFILE\",\"contentType\":\"image/jpeg\",\"fileSize\":1843200}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.uploadUrl").value("https://upload.example/put"))
                .andExpect(jsonPath("$.data.fileKey").value("dev/pet-profile/1/a.jpg"))
                .andExpect(jsonPath("$.data.expiresIn").value(300));

        verify(fileService).createUploadUrl(USER_ID, FilePurpose.PET_PROFILE, "image/jpeg", 1_843_200L);
    }

    @Test
    void 필수값이_없거나_잘못되면_서비스를_부르지_않고_400이다() throws Exception {
        String[] bodies = {
                "{}",
                "{\"contentType\":\"image/jpeg\",\"fileSize\":100}",
                "{\"purpose\":\"PET_PROFILE\",\"fileSize\":100}",
                "{\"purpose\":\"PET_PROFILE\",\"contentType\":\"  \",\"fileSize\":100}",
                "{\"purpose\":\"PET_PROFILE\",\"contentType\":\"image/jpeg\"}",
                "{\"purpose\":\"PET_PROFILE\",\"contentType\":\"image/jpeg\",\"fileSize\":0}",
                "{\"purpose\":\"PET_PROFILE\",\"contentType\":\"image/jpeg\",\"fileSize\":-5}",
                "{\"purpose\":\"UNKNOWN\",\"contentType\":\"image/jpeg\",\"fileSize\":100}",
        };

        for (String body : bodies) {
            mockMvc.perform(post("/api/files/presigned-url").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        verifyNoInteractions(fileService);
    }

    @Test
    void 허용하지_않는_형식은_400과_오류_코드를_돌려준다() throws Exception {
        when(fileService.createUploadUrl(USER_ID, FilePurpose.WEBTOON_SOURCE, "image/gif", 100L))
                .thenThrow(new CustomException(CustomErrorCode.FILE_TYPE_NOT_ALLOWED));

        mockMvc.perform(post("/api/files/presigned-url")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purpose\":\"WEBTOON_SOURCE\",\"contentType\":\"image/gif\",\"fileSize\":100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomErrorCode.FILE_TYPE_NOT_ALLOWED.getCode()));
    }
}
