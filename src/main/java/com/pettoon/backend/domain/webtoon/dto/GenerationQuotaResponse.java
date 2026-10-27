package com.pettoon.backend.domain.webtoon.dto;

public record GenerationQuotaResponse(
        QuotaWindowResponse daily,
        QuotaWindowResponse monthly
) {
}
