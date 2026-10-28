package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param resetAt 한도가 초기화되는 시각 (한국 시간, 예: 2026-10-29T00:00:00+09:00)
 */
public record QuotaWindowResponse(
        @Schema(description = "한도", example = "2")
        int limit,

        @Schema(description = "사용한 횟수", example = "1")
        long used,

        @Schema(description = "남은 횟수", example = "1")
        long remaining,

        @Schema(description = "한도가 초기화되는 시각(한국 시간)", example = "2026-10-30T00:00:00+09:00")
        String resetAt
) {
}
