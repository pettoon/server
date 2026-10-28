package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * @param hashtags     해시태그 코드(WEBTOON_TAG)
 * @param hashtagNames 화면에 보여 줄 해시태그 이름. hashtags와 같은 순서
 */
public record WebtoonSaveResponse(
        Long id,
        Long generationId,
        String imageUrl,
        String content,
        List<String> hashtags,
        List<String> hashtagNames,
        LocalDate recordDate,
        boolean isFavorite
) {
}
