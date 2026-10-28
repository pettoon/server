package com.pettoon.backend.domain.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param count 바꾼 뒤 앨범에 담긴 만화 수
 */
public record AlbumWebtoonsResponse(
        @Schema(description = "바꾼 뒤 앨범에 담긴 만화 수", example = "3")
        long count
) {
}
