
package com.pettoon.backend.domain.story.controller;

import com.pettoon.backend.domain.story.dto.StoryCommentLikeResponse;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Story", description = "스토리 및 댓글 관리 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/comments")
public class StoryCommentLikeController {

   /* @Operation(
            summary = "스토리 댓글 좋아요 등록",
            description = "특정 댓글에 좋아요를 등록합니다."
    )
    @ApiResponse(responseCode = "200", description = "댓글 좋아요 등록 성공")
    @PostMapping("/{commentId}/likes")
    public ResponseEntity<BaseResponse<Void>> likeComment(
            @Parameter(description = "댓글 ID", example = "13")
            @PathVariable Long commentId
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "스토리 댓글 좋아요 취소",
            description = "특정 댓글에 등록한 좋아요를 취소합니다."
    )
    @ApiResponse(responseCode = "200", description = "댓글 좋아요 취소 성공")
    @DeleteMapping("/{commentId}/likes")
    public ResponseEntity<BaseResponse<StoryCommentLikeResponse>> unlikeComment(
            @Parameter(description = "댓글 ID", example = "13")
            @PathVariable Long commentId
    ) {
        return notImplemented();
    }*/

    // ==================== 미구현 API 공통 처리 ====================

    private <T> ResponseEntity<BaseResponse<T>> notImplemented() {
        return ResponseEntity
                .status(HttpStatus.NOT_IMPLEMENTED)
                .body(BaseResponse.fail(501, "아직 구현되지 않은 API입니다."));
    }
}
