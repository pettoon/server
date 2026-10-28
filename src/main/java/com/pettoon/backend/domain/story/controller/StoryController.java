
package com.pettoon.backend.domain.story.controller;

import com.pettoon.backend.domain.story.dto.*;
import com.pettoon.backend.domain.story.service.StoryFeedService;
import com.pettoon.backend.domain.story.service.StoryLikeService;
import com.pettoon.backend.domain.story.service.StoryManageService;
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

    private final StoryManageService storyManageService;
    private final StoryFeedService storyFeedService;
    private final StoryLikeService storyLikeService;

    @Operation(
            summary = "전체 스토리 목록 조회",
            description = "전체 공개(PUBLIC) 스토리를 최신순으로 커서 기반으로 조회합니다. 커서는 이전 응답의 nextCursor(마지막 스토리 ID)입니다."
    )
    @ApiResponse(responseCode = "200", description = "전체 스토리 목록 조회 성공")
    @GetMapping
    public ResponseEntity<BaseResponse<StoryListResponse>> getStories(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "다음 페이지 조회 커서", example = "12")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "조회할 스토리 수 (1~50, 기본 10)", example = "10")
            @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyFeedService.getPublicFeed(userId, cursor, size)));
    }

    @Operation(
            summary = "친구 스토리 목록 조회",
            description = "내가 팔로우하는 사용자의 스토리(전체 공개와 친구 공개)를 최신순으로 커서 기반으로 조회합니다. 내 스토리는 나오지 않습니다."
    )
    @ApiResponse(responseCode = "200", description = "친구 스토리 목록 조회 성공")
    @GetMapping("/friends")
    public ResponseEntity<BaseResponse<StoryListResponse>> getFriendStories(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "다음 페이지 조회 커서", example = "12")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "조회할 스토리 수 (1~50, 기본 10)", example = "10")
            @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyFeedService.getFriendFeed(userId, cursor, size)));
    }

    @Operation(
            summary = "스토리 등록",
            description = "내 웹툰(webtoonId)과 원본 사진(originalImageKeys, 선택), 내용(최대 100자), 공개 범위로 스토리를 등록합니다. "
                    + "같은 웹툰으로 여러 번 올릴 수 있습니다. 원본 사진은 업로드 주소 발급(purpose=STORY_ORIGINAL)로 먼저 올립니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 등록 성공")
    @ApiResponse(responseCode = "400", description = "잘못된 입력, 내 사진이 아닌 키, 올리지 않은 사진")
    @ApiResponse(responseCode = "404", description = "내 웹툰이 아님")
    @PostMapping
    public ResponseEntity<BaseResponse<StoryCreateResponse>> createStory(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody StoryCreateRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyManageService.create(userId, request)));
    }

    @Operation(
            summary = "스토리 상세 조회",
            description = "스토리 수정 화면을 채울 때 씁니다. 연결된 웹툰, 원본 사진, 내용, 공개 범위를 돌려줍니다. 지금은 내 스토리만 조회할 수 있습니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 상세 조회 성공")
    @ApiResponse(responseCode = "404", description = "내 스토리가 아님 (6001)")
    @GetMapping("/{storyId}")
    public ResponseEntity<BaseResponse<StoryDetailResponse>> getStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyManageService.getDetail(userId, storyId)));
    }

    @Operation(
            summary = "스토리 수정",
            description = "내 스토리의 웹툰, 원본 사진, 내용, 공개 범위를 수정합니다. 보내지 않은 항목은 바꾸지 않습니다. "
                    + "원본 사진 목록은 통째로 바뀌며 빠진 사진 파일은 지워집니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 수정 성공")
    @ApiResponse(responseCode = "404", description = "내 스토리 또는 내 웹툰이 아님")
    @PatchMapping("/{storyId}")
    public ResponseEntity<BaseResponse<StoryUpdateResponse>> updateStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId,

            @Valid @RequestBody StoryUpdateRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyManageService.update(userId, storyId, request)));
    }

    @Operation(
            summary = "스토리 삭제",
            description = "내 스토리를 삭제합니다. 스토리의 댓글·답글·좋아요와 원본 사진 파일도 함께 지워지고 되돌릴 수 없습니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 삭제 성공")
    @ApiResponse(responseCode = "404", description = "내 스토리가 아님 (6001)")
    @DeleteMapping("/{storyId}")
    public ResponseEntity<BaseResponse<Void>> deleteStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId
    ) {
        storyManageService.delete(userId, storyId);

        return ResponseEntity.ok(BaseResponse.success(null));
    }

    @Operation(
            summary = "스토리 여러 개 삭제",
            description = "스토리 관리의 선택 모드에서 고른 스토리를 한꺼번에 지웁니다(최대 100개). 하나라도 내 스토리가 아니면 "
                    + "아무것도 지우지 않고 404입니다. 지우는 규칙은 단건 삭제와 같습니다."
    )
    @ApiResponse(responseCode = "200", description = "삭제 성공")
    @ApiResponse(responseCode = "404", description = "내 스토리가 아닌 것이 있음 (6001)")
    @PostMapping("/bulk-delete")
    public ResponseEntity<BaseResponse<StoryBulkDeleteResponse>> deleteStories(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody StoryBulkDeleteRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyManageService.deleteMany(userId, request.storyIds())));
    }

    @Operation(
            summary = "스토리 좋아요 등록",
            description = "볼 수 있는 스토리에 좋아요를 누릅니다. 이미 눌렀어도 오류 없이 현재 상태를 돌려줍니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 좋아요 등록 성공")
    @ApiResponse(responseCode = "404", description = "없거나 볼 수 없는 스토리 (6001)")
    @PostMapping("/{storyId}/likes")
    public ResponseEntity<BaseResponse<StoryLikeResponse>> likeStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyLikeService.like(userId, storyId)));
    }

    @Operation(
            summary = "스토리 좋아요 취소",
            description = "스토리에 누른 좋아요를 취소합니다. 누르지 않았어도 오류 없이 현재 상태를 돌려줍니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 좋아요 취소 성공")
    @ApiResponse(responseCode = "404", description = "없는 스토리 (6001)")
    @DeleteMapping("/{storyId}/likes")
    public ResponseEntity<BaseResponse<StoryLikeResponse>> unlikeStory(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyLikeService.unlike(userId, storyId)));
    }

    @Operation(
            summary = "스토리 댓글 목록 조회",
            description = "특정 스토리의 댓글과 대댓글을 커서 기반으로 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 댓글 목록 조회 성공")
    @GetMapping("/{storyId}/comments")
    public ResponseEntity<BaseResponse<StoryCommentListResponse>> getComments(
            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId,

            @Parameter(description = "다음 페이지 조회 커서", example = "13")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "조회할 댓글 수", example = "10")
            @RequestParam(required = false) Integer size
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "스토리 댓글 등록",
            description = "특정 스토리에 일반 댓글 또는 대댓글을 등록합니다."
    )
    @ApiResponse(responseCode = "200", description = "스토리 댓글 등록 성공")
    @PostMapping("/{storyId}/comments")
    public ResponseEntity<BaseResponse<StoryCommentCreateResponse>> createComment(
            @Parameter(description = "스토리 ID", example = "25")
            @PathVariable Long storyId,

            @RequestBody StoryCommentCreateRequest request
    ) {
        return notImplemented();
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
    // ==================== 미구현 API 공통 처리 ====================

    private <T> ResponseEntity<BaseResponse<T>> notImplemented() {
        return ResponseEntity
                .status(HttpStatus.NOT_IMPLEMENTED)
                .body(BaseResponse.fail(501, "아직 구현되지 않은 API입니다."));
    }
}
