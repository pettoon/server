package com.pettoon.backend.domain.webtoon.dto;

import jakarta.validation.constraints.NotNull;

public record RevisionSelectRequest(
        @NotNull(message = "use는 필수입니다. (BEFORE 또는 AFTER)")
        RevisionChoice use
) {
}
