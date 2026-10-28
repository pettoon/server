package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

public record WebtoonSaveResponse(
        Long id,
        Long generationId,
        String imageUrl,
        String content,
        List<String> hashtags,
        LocalDate recordDate,
        boolean isFavorite
) {
}
