package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * @param days       만화가 있는 날만 날짜순으로 담는다
 * @param monthCount from이 속한 달의 만화 수
 * @param totalCount 전체 만화 수
 */
public record WebtoonCalendarResponse(
        @Schema(description = "만화가 있는 날만 날짜순")
        List<CalendarDayResponse> days,

        @Schema(description = "from이 속한 달의 만화 수", example = "6")
        long monthCount,

        @Schema(description = "전체 만화 수", example = "24")
        long totalCount
) {
}
