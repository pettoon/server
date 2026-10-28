package com.pettoon.backend.domain.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AlbumUpdateRequest(
        @Schema(description = "바꿀 앨범 이름(최대 100자)", example = "가을 산책")
        @NotBlank(message = "앨범 이름은 필수입니다.")
        @Size(max = 100, message = "앨범 이름은 100자 이하여야 합니다.")
        String name
) {
}
