package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record RevisionSelectRequest(
        @Schema(description = "BEFORE(수정 전) 또는 AFTER(수정 후)", example = "AFTER")
        @NotNull(message = "use는 필수입니다. (BEFORE 또는 AFTER)")
        RevisionChoice use
) {
}
