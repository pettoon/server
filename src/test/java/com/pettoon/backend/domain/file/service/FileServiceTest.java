package com.pettoon.backend.domain.file.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pettoon.backend.domain.file.dto.FilePurpose;
import com.pettoon.backend.domain.file.dto.PresignedUrlResponse;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.UploadProperties;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FileServiceTest {

    private static final long MAX_BYTES = 10L * 1024 * 1024;

    @Mock
    private StorageService storageService;

    private FileService fileService;

    @BeforeEach
    void setUp() {
        fileService = new FileService(storageService, new UploadProperties("dev", MAX_BYTES, 5));
    }

    @Test
    void 내_경로의_fileKey와_업로드_주소를_돌려준다() {
        when(storageService.presignPut(anyString(), eq("image/jpeg"), eq(1_843_200L), eq(Duration.ofMinutes(5))))
                .thenReturn("https://upload.example/put");

        PresignedUrlResponse response =
                fileService.createUploadUrl(12L, FilePurpose.PET_PROFILE, "image/jpeg", 1_843_200L);

        assertThat(response.uploadUrl()).isEqualTo("https://upload.example/put");
        assertThat(response.expiresIn()).isEqualTo(300);
        assertThat(response.fileKey()).matches("dev/pet-profile/12/[0-9a-f-]{36}\\.jpg");
        verify(storageService).presignPut(response.fileKey(), "image/jpeg", 1_843_200L, Duration.ofMinutes(5));
    }

    @Test
    void 용도는_폴더로_형식은_확장자로_들어간다() {
        when(storageService.presignPut(anyString(), anyString(), eq(100L), eq(Duration.ofMinutes(5))))
                .thenReturn("https://upload.example/put");

        assertThat(fileService.createUploadUrl(3L, FilePurpose.WEBTOON_SOURCE, "image/png", 100L).fileKey())
                .matches("dev/webtoon-source/3/[0-9a-f-]{36}\\.png");
        assertThat(fileService.createUploadUrl(3L, FilePurpose.STORY_ORIGINAL, "image/webp", 100L).fileKey())
                .matches("dev/story-original/3/[0-9a-f-]{36}\\.webp");
    }

    @Test
    void 같은_요청도_매번_다른_fileKey를_만든다() {
        when(storageService.presignPut(anyString(), anyString(), eq(100L), eq(Duration.ofMinutes(5))))
                .thenReturn("https://upload.example/put");

        String first = fileService.createUploadUrl(3L, FilePurpose.PET_PROFILE, "image/png", 100L).fileKey();
        String second = fileService.createUploadUrl(3L, FilePurpose.PET_PROFILE, "image/png", 100L).fileKey();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void 허용하지_않는_형식은_주소를_만들지_않고_400이다() {
        for (String contentType : new String[] {"image/gif", "application/pdf", "IMAGE/JPEG", "image/jpeg; charset=x", ""}) {
            assertThatThrownBy(() -> fileService.createUploadUrl(1L, FilePurpose.PET_PROFILE, contentType, 100L))
                    .isInstanceOfSatisfying(CustomException.class, e ->
                            assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.FILE_TYPE_NOT_ALLOWED));
        }

        verifyNoInteractions(storageService);
    }

    @Test
    void 만화_원본은_서버가_읽을_수_있는_jpeg_png만_받는다() {
        assertThatThrownBy(() -> fileService.createUploadUrl(1L, FilePurpose.WEBTOON_SOURCE, "image/webp", 100L))
                .isInstanceOfSatisfying(CustomException.class, e -> {
                    assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.FILE_TYPE_NOT_ALLOWED);
                    assertThat(e.getMessage()).contains("image/jpeg", "image/png").doesNotContain("webp");
                });

        verifyNoInteractions(storageService);
    }

    @Test
    void 최대_크기까지는_허용하고_넘으면_400이다() {
        when(storageService.presignPut(anyString(), anyString(), eq(MAX_BYTES), eq(Duration.ofMinutes(5))))
                .thenReturn("https://upload.example/put");

        assertThatCode(() -> fileService.createUploadUrl(1L, FilePurpose.PET_PROFILE, "image/jpeg", MAX_BYTES))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> fileService.createUploadUrl(1L, FilePurpose.PET_PROFILE, "image/jpeg", MAX_BYTES + 1))
                .isInstanceOfSatisfying(CustomException.class, e -> {
                    assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.FILE_TOO_LARGE);
                    assertThat(e.getMessage()).contains("10MB");
                });
    }

    @Test
    void 내가_이_용도로_받은_fileKey는_통과한다() {
        String key = "dev/webtoon-source/12/" + UUID.randomUUID() + ".png";

        assertThatCode(() -> fileService.requireOwnedKey(12L, FilePurpose.WEBTOON_SOURCE, key))
                .doesNotThrowAnyException();
    }

    @Test
    void 남의_경로나_다른_용도나_엉뚱한_경로의_fileKey는_400이다() {
        String uuid = UUID.randomUUID().toString();
        String[] rejected = {
                "dev/webtoon-source/13/" + uuid + ".png",                  // 남의 폴더
                "dev/pet-profile/12/" + uuid + ".png",                     // 다른 용도
                "prod/webtoon-source/12/" + uuid + ".png",                 // 다른 환경
                "dev/webtoon-source/12/../13/" + uuid + ".png",            // 상위 경로
                "dev/webtoon-source/12/sub/" + uuid + ".png",              // 하위 폴더
                "dev/webtoon-source/12/" + uuid + ".gif",                  // 허용하지 않는 확장자
                "dev/webtoon-source/12/" + uuid.toUpperCase() + ".png",    // 우리가 만들지 않는 이름
                "dev/webtoon-source/12/photo.png",                         // UUID가 아님
                "dev/webtoon-source/12/" + uuid,                           // 확장자 없음
                "https://evil.example/" + uuid + ".png",
                "",
                "  ",
        };

        for (String key : rejected) {
            assertThatThrownBy(() -> fileService.requireOwnedKey(12L, FilePurpose.WEBTOON_SOURCE, key))
                    .as(key)
                    .isInstanceOfSatisfying(CustomException.class, e ->
                            assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_FILE_KEY));
        }
        assertThatThrownBy(() -> fileService.requireOwnedKey(12L, FilePurpose.WEBTOON_SOURCE, null))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_FILE_KEY));
    }

    @Test
    void userId는_폴더_단위로만_일치한다() {
        // 1번 사용자가 12번 사용자의 폴더(dev/.../12/)가 아니라 dev/.../1/ 에서 시작하는 다른 경로를 쓰지 못한다
        String key = "dev/webtoon-source/12/" + UUID.randomUUID() + ".png";

        assertThatThrownBy(() -> fileService.requireOwnedKey(1L, FilePurpose.WEBTOON_SOURCE, key))
                .isInstanceOf(CustomException.class);
    }
}
