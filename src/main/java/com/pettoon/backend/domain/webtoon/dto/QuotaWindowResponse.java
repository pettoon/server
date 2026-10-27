package com.pettoon.backend.domain.webtoon.dto;

/**
 * @param resetAt 한도가 초기화되는 시각 (한국 시간, 예: 2026-10-29T00:00:00+09:00)
 */
public record QuotaWindowResponse(
        int limit,
        long used,
        long remaining,
        String resetAt
) {
}
