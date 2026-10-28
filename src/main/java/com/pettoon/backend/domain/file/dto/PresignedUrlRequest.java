package com.pettoon.backend.domain.file.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * @param contentType image/jpeg, image/png, image/webp 중 하나. 업로드할 때 같은 값을 Content-Type으로 보내야 한다.
 * @param fileSize    올릴 파일의 바이트 수. 업로드할 때 본문 크기와 같아야 한다.
 */
public record PresignedUrlRequest(
        @Schema(description = "업로드 용도: PET_PROFILE, WEBTOON_SOURCE, STORY_ORIGINAL", example = "WEBTOON_SOURCE")
        @NotNull(message = "purpose는 필수입니다.")
        FilePurpose purpose,

        @Schema(description = "image/jpeg, image/png, image/webp 중 하나. 업로드할 때 같은 Content-Type을 보냄", example = "image/png")
        @NotBlank(message = "contentType은 필수입니다.")
        String contentType,

        @Schema(description = "올릴 파일의 바이트 수. 업로드할 때 본문 크기와 같아야 함", example = "2048000")
        @NotNull(message = "fileSize는 필수입니다.")
        @Positive(message = "fileSize는 1 이상이어야 합니다.")
        Long fileSize
) {
}
