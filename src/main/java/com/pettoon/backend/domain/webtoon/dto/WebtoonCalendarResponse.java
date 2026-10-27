package com.pettoon.backend.domain.webtoon.dto;

import java.util.List;

/**
 * @param days       만화가 있는 날만 날짜순으로 담는다
 * @param monthCount from이 속한 달의 만화 수
 * @param totalCount 전체 만화 수
 */
public record WebtoonCalendarResponse(
        List<CalendarDayResponse> days,
        long monthCount,
        long totalCount
) {
}
