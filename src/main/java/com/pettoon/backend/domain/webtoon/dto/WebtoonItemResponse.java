package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

/** 날짜별 조회(C-2)에서 내려주는 만화 한 건 */
public record WebtoonItemResponse(
        Long id,
        String imageUrl,
        String content,
        List<String> tags,
        LocalDate recordDate
) {
}
