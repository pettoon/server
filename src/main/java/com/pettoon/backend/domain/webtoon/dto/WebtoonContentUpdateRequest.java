package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record WebtoonContentUpdateRequest(
        @Schema(description = "새 일기 문구(최대 100자)", example = "오늘은 비가 와서 집에서 놀았어요")
        @NotNull(message = "일기 문구는 필수입니다.")
        @Size(max = 100, message = "일기 문구는 100자 이하여야 합니다.")
        String content
) {
}
