package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * @param tags     해시태그 코드(WEBTOON_TAG)
 * @param tagNames 화면에 보여 줄 해시태그 이름. tags와 같은 순서
 */
public record GalleryItemResponse(
        Long id,
        String thumbnailUrl,
        LocalDate recordDate,
        List<String> tags,
        List<String> tagNames,
        boolean isFavorite
) {
}
