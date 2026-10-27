package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * @param imageUrl         3컷 합성 이미지
 * @param cuts             컷 1~3 이미지
 * @param sourceImageUrls  만화를 만들 때 올린 원본 사진
 * @param albumIds         이 만화를 담은 앨범
 * @param linkedStoryCount 이 만화로 올린 스토리 수 (삭제 알럿용)
 */
public record WebtoonDetailResponse(
        Long id,
        String imageUrl,
        List<String> cuts,
        String content,
        List<String> tags,
        LocalDate recordDate,
        List<String> sourceImageUrls,
        boolean isFavorite,
        List<Long> albumIds,
        long linkedStoryCount
) {
}
