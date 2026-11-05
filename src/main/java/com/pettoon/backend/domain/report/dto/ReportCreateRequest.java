
package com.pettoon.backend.domain.report.dto;

import com.pettoon.backend.domain.report.entity.ReportReason;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportCreateRequest(

        @Schema(
                description = "신고 사유 (IMPERSONATION, ABUSIVE_LANGUAGE, INAPPROPRIATE_CONTENT, SPAM, ILLEGAL_ACTIVITY, OTHER)",
                example = "SPAM",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        @NotNull
        ReportReason reason,

        @Schema(
                description = "신고 상세 설명 (최대 100자, 신고 사유가 OTHER인 경우 필수)",
                example = "반복적으로 광고성 댓글을 작성합니다.",
                maxLength = 100
        )
        @Size(max = 100)
        String description

) {
}
