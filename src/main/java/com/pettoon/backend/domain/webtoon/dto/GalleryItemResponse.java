package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

public record GalleryItemResponse(
        Long id,
        String thumbnailUrl,
        LocalDate recordDate,
        List<String> tags,
        boolean isFavorite
) {
}
