package com.pettoon.backend.domain.webtoon.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record WebtoonContentUpdateRequest(
        @NotNull(message = "일기 문구는 필수입니다.")
        @Size(max = 100, message = "일기 문구는 100자 이하여야 합니다.")
        String content
) {
}
