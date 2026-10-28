package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record GenerationQuotaResponse(
        @Schema(description = "하루 한도")
        QuotaWindowResponse daily,

        @Schema(description = "월 한도")
        QuotaWindowResponse monthly
) {
}
