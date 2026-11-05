
package com.pettoon.backend.domain.report.controller;

import com.pettoon.backend.domain.report.dto.ReportCreateRequest;
import com.pettoon.backend.domain.report.service.ReportService;
import com.pettoon.backend.global.common.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Report", description = "사용자 및 커뮤니티 신고 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    @Operation(
            summary = "사용자 신고",
            description = "로그인한 사용자가 특정 사용자를 신고합니다. 신고 사유와 상세 설명을 입력할 수 있습니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "사용자 신고 성공"
    )
    @PostMapping("/users/{userId}")
    public ResponseEntity<BaseResponse<Void>> reportUser(
            @AuthenticationPrincipal Long loginUserId,

            @Parameter(
                    description = "신고할 사용자 ID",
                    example = "4",
                    required = true
            )
            @PathVariable Long userId,

            @Valid @RequestBody ReportCreateRequest request
    ) {
        reportService.reportUser(loginUserId, userId, request);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }

    @Operation(
            summary = "스토리 신고",
            description = "로그인한 사용자가 특정 스토리를 신고합니다. 신고 사유와 상세 설명을 입력할 수 있습니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "스토리 신고 성공"
    )
    @PostMapping("/stories/{storyId}")
    public ResponseEntity<BaseResponse<Void>> reportStory(
            @AuthenticationPrincipal Long loginUserId,

            @Parameter(
                    description = "신고할 스토리 ID",
                    example = "14",
                    required = true
            )
            @PathVariable Long storyId,

            @Valid @RequestBody ReportCreateRequest request
    ) {
        reportService.reportStory(loginUserId, storyId, request);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }

    @Operation(
            summary = "댓글 및 대댓글 신고",
            description = "로그인한 사용자가 특정 댓글 또는 대댓글을 신고합니다. 신고 사유와 상세 설명을 입력할 수 있습니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "댓글 신고 성공"
    )
    @PostMapping("/comments/{commentId}")
    public ResponseEntity<BaseResponse<Void>> reportComment(
            @AuthenticationPrincipal Long loginUserId,

            @Parameter(
                    description = "신고할 댓글 또는 대댓글 ID",
                    example = "14",
                    required = true
            )
            @PathVariable Long commentId,

            @Valid @RequestBody ReportCreateRequest request
    ) {
        reportService.reportComment(loginUserId, commentId, request);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }
}
