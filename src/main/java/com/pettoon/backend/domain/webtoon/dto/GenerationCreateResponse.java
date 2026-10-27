package com.pettoon.backend.domain.webtoon.dto;

/**
 * @param status                생성 상태. 처음에는 PROCESSING이고, 앱이 D-2로 폴링해 결과를 받는다.
 * @param remainingToday        이번 요청을 포함해 차감한 뒤 오늘 남은 횟수
 * @param remainingThisMonth    이번 요청을 포함해 차감한 뒤 이번 달 남은 횟수
 */
public record GenerationCreateResponse(
        Long generationId,
        String status,
        long remainingToday,
        long remainingThisMonth
) {
}
