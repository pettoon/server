package com.pettoon.backend.domain.webtoon.dto;

import java.time.LocalDate;
import java.util.List;

public record CalendarDayResponse(
        LocalDate date,
        Long webtoonId,
        String thumbnailUrl,
        String content,
        List<String> tags
) {
}
