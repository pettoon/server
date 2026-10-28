package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param status                생성 상태. 처음에는 PROCESSING이고, 앱이 D-2로 폴링해 결과를 받는다.
 * @param remainingToday        이번 요청을 포함해 차감한 뒤 오늘 남은 횟수
 * @param remainingThisMonth    이번 요청을 포함해 차감한 뒤 이번 달 남은 횟수
 */
public record GenerationCreateResponse(
        @Schema(description = "생성 건 ID. 이 값으로 GET /api/webtoon-generations/{id}를 폴링한다", example = "28")
        Long generationId,

        @Schema(description = "생성 상태", example = "PROCESSING")
        String status,

        @Schema(description = "오늘 남은 생성 횟수", example = "1")
        long remainingToday,

        @Schema(description = "이번 달 남은 생성 횟수", example = "13")
        long remainingThisMonth
) {
}
