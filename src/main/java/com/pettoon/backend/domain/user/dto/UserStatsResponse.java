package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "사용자 활동 통계 응답")
public record UserStatsResponse(

        @Schema(description = "전체 웹툰 수", example = "24")
        Integer webtoonCount,

        @Schema(description = "전체 스토리 수", example = "13")
        Integer storyCount,

        @Schema(description = "친구 수", example = "5")
        Integer friendCount

) {
}