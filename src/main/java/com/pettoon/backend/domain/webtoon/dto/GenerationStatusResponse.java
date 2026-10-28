package com.pettoon.backend.domain.webtoon.dto;

public record GenerationStatusResponse(
        Long generationId,
        String status
) {
}
