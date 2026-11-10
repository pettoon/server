
package com.pettoon.backend.domain.story.controller;

import com.pettoon.backend.domain.story.dto.*;
import com.pettoon.backend.domain.story.service.StoryService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Story", description = "스토리 및 댓글 관리 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/stories")
public class StoryController {

    private final StoryService storyService;

    @Operation(
            summary = "전체 스토리 목록 조회",
            description = "모든 사용자의 전체 공개(PUBLIC) 스토리를 최신순으로 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "전체 스토리 목록 조회 성공")
    @GetMapping
    public ResponseEntity<BaseResponse<StoryListResponse>> getStories(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "다음 페이지 조회 커서", example = "12")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "조회할 스토리 수 (기본값 20, 최대 100)", example = "20")
            @RequestParam(defaultValue = "20") int size
    ) {
        StoryListResponse response = storyService.getAllStories(
                userId,
                cursor,
                size
        );

        return ResponseEntity.ok(
                BaseResponse.success(response)
        );
    }

    @Operation(
            summary = "스토리 상세 조회",
            description = "스토리 ID로 상세 정보를 조회합니다. " +
                    "본인 스토리 또는 공개 범위에 따라 접근 가능한 스토리만 조회할 수 있습니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "스토리 상세 조회 성공"
    )
    @GetMapping("/{storyId}")
    public ResponseEntity<BaseResponse<StoryListItemResponse>> getStoryDetail(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "조회할 스토리 ID", example = "12")
            @PathVariable Long storyId
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        storyService.getStoryDetail(userId, storyId)
                )
        );
    }

    @Operation(
            summary = "친구 스토리 목록 조회",
            description = "서로 맞팔로우한 친구가 작성한 친구 공개(FRIENDS) 스토리를 최신순으로 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "친구 스토리 목록 조회 성공")
    @GetMapping("/friends")
    public ResponseEntity<BaseResponse<StoryListResponse>> getFriendStories(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "다음 페이지 조회 커서", example = "12")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "조회할 스토리 수 (기본값 20, 최대 100)", example = "20")
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        storyService.getFriendStories(userId, cursor, size)
                )
        );
    }

    @Operation(
            summary = "스토리 등록",
            description = "내 웹툰을 선택하고 내용과 공개 범위를 설정하여 스토리를 등록합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 등록 성공")
    @PostMapping
    public ResponseEntity<BaseResponse<StoryCreateResponse>> createStory(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody StoryCreateRequest request
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        storyService.createStory(userId, request)
                )
        );
    }


    @Operation(
            summary = "스토리 수정",
            description = "본인이 작성한 스토리의 내용과 공개 범위를 수정합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 수정 성공")
    @PatchMapping("/{storyId}")
    public ResponseEntity<BaseResponse<StoryUpdateResponse>> updateStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId,

            @Valid @RequestBody StoryUpdateRequest request
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        storyService.updateStory(userId, storyId, request)
                )
        );
    }



    @Operation(
            summary = "스토리 삭제",
            description = "본인이 작성한 스토리를 삭제합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 삭제 성공")
    @DeleteMapping("/{storyId}")
    public ResponseEntity<BaseResponse<Void>> deleteStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId
    ) {
        storyService.deleteStory(userId, storyId);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }


    @Operation(
            summary = "스토리 좋아요 등록",
            description = "로그인한 사용자가 특정 스토리에 좋아요를 등록합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 좋아요 등록 성공")
    @PostMapping("/{storyId}/likes")
    public ResponseEntity<BaseResponse<Void>> likeStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "12")
            @PathVariable Long storyId
    ) {
        storyService.likeStory(userId, storyId);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }

    @Operation(
            summary = "스토리 좋아요 취소",
            description = "로그인한 사용자가 특정 스토리에 등록한 좋아요를 취소합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 좋아요 취소 성공")
    @DeleteMapping("/{storyId}/likes")
    public ResponseEntity<BaseResponse<Void>> unlikeStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "12")
            @PathVariable Long storyId
    ) {
        storyService.unlikeStory(userId, storyId);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }


    @Operation(
            summary = "스토리 댓글 목록 조회",
            description = "특정 스토리의 일반 댓글과 대댓글을 조회합니다. " +
                    "일반 댓글은 오래된 순으로 정렬하며, " +
                    "각 일반 댓글의 대댓글은 replies 목록에 포함됩니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "스토리 댓글 목록 조회 성공"
    )
    @GetMapping("/{storyId}/comments")
    public ResponseEntity<BaseResponse<StoryCommentListResponse>> getComments(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "14")
            @PathVariable Long storyId,

            @Parameter(description = "마지막으로 조회한 일반 댓글 ID")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "조회할 일반 댓글 개수 (기본 20개, 최대 100개)")
            @RequestParam(required = false, defaultValue = "20") Integer size
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        storyService.getComments(userId, storyId, cursor, size)
                )
        );
    }


    @Operation(
            summary = "스토리 댓글 등록",
            description = "로그인한 사용자가 특정 스토리에 일반 댓글 또는 대댓글을 등록합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 댓글 등록 성공")
    @PostMapping("/{storyId}/comments")
    public ResponseEntity<BaseResponse<StoryCommentCreateResponse>> createComment(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId,

            @Valid @RequestBody StoryCommentCreateRequest request
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        storyService.createComment(userId, storyId, request)
                )
        );
    }

    /*
    댓글 수정/삭제는 보류

    @Operation(
            summary = "스토리 댓글 수정",
            description = "본인이 작성한 댓글의 내용을 수정합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 댓글 수정 성공")
    @PatchMapping("/{storyId}/comments/{commentId}")
    public ResponseEntity<BaseResponse<StoryCommentUpdateResponse>> updateComment(
            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId,

            @Parameter(description = "댓글 ID", example = "13")
            @PathVariable Long commentId,

            @RequestBody StoryCommentUpdateRequest request
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "스토리 댓글 삭제",
            description = "본인이 작성한 댓글을 삭제합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 댓글 삭제 성공")
    @DeleteMapping("/{storyId}/comments/{commentId}")
    public ResponseEntity<BaseResponse<Void>> deleteComment(
            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId,

            @Parameter(description = "댓글 ID", example = "13")
            @PathVariable Long commentId
    ) {
        return notImplemented();
    }
    */

    private <T> ResponseEntity<BaseResponse<T>> notImplemented() {
        return ResponseEntity
                .status(HttpStatus.NOT_IMPLEMENTED)
                .body(BaseResponse.fail(501, "아직 구현되지 않은 API입니다."));
    }
}
