package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record FavoriteResponse(
        @Schema(description = "바뀐 뒤 즐겨찾기 여부", example = "true")
        boolean isFavorite
) {
}
