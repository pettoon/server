package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record GenerationStatusResponse(
        @Schema(description = "생성 건 ID", example = "28")
        Long generationId,

        @Schema(description = "중단 뒤 상태", example = "CANCELED")
        String status
) {
}
