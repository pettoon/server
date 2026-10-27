package com.pettoon.backend.domain.album.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AlbumUpdateRequest(
        @NotBlank(message = "앨범 이름은 필수입니다.")
        @Size(max = 100, message = "앨범 이름은 100자 이하여야 합니다.")
        String name
) {
}
