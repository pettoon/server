
package com.pettoon.backend.domain.report.dto;

import com.pettoon.backend.domain.report.entity.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportCreateRequest(
        @NotNull
        ReportReason reason,

        @Size(max = 100)
        String description
) {
}
