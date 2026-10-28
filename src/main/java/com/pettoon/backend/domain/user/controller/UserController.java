
package com.pettoon.backend.domain.user.controller;

import com.pettoon.backend.domain.story.service.StoryManageService;
import com.pettoon.backend.domain.user.dto.*;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "User", description = "사용자 마이페이지 및 프로필 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {

    private final StoryManageService storyManageService;

    @Operation(
            summary = "활동 통계 조회",
            description = "로그인한 사용자의 웹툰 수, 스토리 수, 친구 수를 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "활동 통계 조회 성공")
    @GetMapping("/me/stats")
    public ResponseEntity<BaseResponse<UserStatsResponse>> getMyStats() {
        return notImplemented();
    }

    @Operation(
            summary = "회원 탈퇴",
            description = "로그인한 사용자의 계정을 탈퇴 처리합니다."
    )
    @ApiResponse(responseCode = "200", description = "회원 탈퇴 성공")
    @DeleteMapping("/me")
    public ResponseEntity<BaseResponse<Void>> withdraw() {
        return notImplemented();
    }

    @Operation(
            summary = "사용자 닉네임 검색",
            description = "닉네임으로 사용자를 검색하고 커서 기반으로 페이지네이션합니다."
    )
    @ApiResponse(responseCode = "200", description = "사용자 검색 성공")
    @GetMapping("/search")
    public ResponseEntity<BaseResponse<UserSearchResponse>> searchUsers(

            @Parameter(
                    description = "검색할 사용자 닉네임",
                    example = "초코",
                    required = true
            )
            @RequestParam String nickname,

            @Parameter(
                    description = "다음 페이지 조회 커서 (첫 조회 시 생략)",
                    example = "12"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회할 사용자 수",
                    example = "10"
            )
            @RequestParam(required = false) Integer size
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "프로필 조회",
            description = "특정 사용자의 프로필을 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "프로필 조회 성공")
    @GetMapping("/{userId}/profile")
    public ResponseEntity<BaseResponse<UserProfileResponse>> getUserProfile(

            @Parameter(
                    description = "조회할 사용자 ID",
                    example = "12",
                    required = true
            )
            @PathVariable Long userId,

            @Parameter(
                    description = "스토리 목록 페이지네이션 커서",
                    example = "21"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회할 스토리 수",
                    example = "10"
            )
            @RequestParam(required = false) Integer size
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "프로필 소개 수정",
            description = "로그인한 사용자의 프로필 소개글을 수정합니다."
    )
    @ApiResponse(responseCode = "200", description = "프로필 소개 수정 성공")
    @PatchMapping("/me/introduction")
    public ResponseEntity<BaseResponse<UserIntroductionResponse>> updateIntroduction(
            @RequestBody UserIntroductionRequest request
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "내 스토리 목록 조회",
            description = "로그인한 사용자가 작성한 스토리 목록을 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "내 스토리 목록 조회 성공")
    @GetMapping("/me/stories")
    public ResponseEntity<BaseResponse<UserStoryListResponse>> getMyStories(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "정렬. 지금은 LATEST(최신순)만 지원하고 생략하면 LATEST", example = "LATEST")
            @RequestParam(required = false) String sort,

            @Parameter(description = "다음 페이지 조회 커서(이전 응답의 nextCursor)", example = "12")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "한 번에 가져올 개수 (1~50, 기본 20)", example = "20")
            @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(BaseResponse.success(storyManageService.getMyStories(userId, sort, cursor, size)));
    }

    @Operation(
            summary = "내 웹툰 목록 조회",
            description = "로그인한 사용자의 웹툰 목록과 전체 및 월별 웹툰 수를 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "내 웹툰 목록 조회 성공")
    @GetMapping("/me/webtoons")
    public ResponseEntity<BaseResponse<UserWebtoonListResponse>> getMyWebtoons(

            @Parameter(
                    description = "다음 페이지 조회 커서 (첫 조회 시 생략)",
                    example = "21"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회할 웹툰 수",
                    example = "10"
            )
            @RequestParam(required = false) Integer size
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "내 원본 사진 목록 조회",
            description = "로그인한 사용자가 업로드한 원본 사진 목록을 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "내 원본 사진 목록 조회 성공")
    @GetMapping("/me/photos")
    public ResponseEntity<BaseResponse<UserPhotoListResponse>> getMyPhotos(

            @Parameter(
                    description = "다음 페이지 조회 커서 (첫 조회 시 생략)",
                    example = "21"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회할 사진 수",
                    example = "10"
            )
            @RequestParam(required = false) Integer size
    ) {
        return notImplemented();
    }

    @Operation(
            summary = "팔로워 목록 조회",
            description = "로그인한 사용자를 팔로우하는 반려동물 목록을 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "팔로워 목록 조회 성공")
    @GetMapping("/me/followers")
    public ResponseEntity<BaseResponse<UserFollowerListResponse>> getMyFollowers() {
        return notImplemented();
    }

    @Operation(
            summary = "팔로잉 목록 조회",
            description = "로그인한 사용자가 팔로우하는 반려동물 목록을 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "팔로잉 목록 조회 성공")
    @GetMapping("/me/following")
    public ResponseEntity<BaseResponse<UserFollowingListResponse>> getMyFollowing() {
        return notImplemented();
    }

    // ==================== 미구현 API 공통 처리 ====================

    private <T> ResponseEntity<BaseResponse<T>> notImplemented() {
        return ResponseEntity
                .status(HttpStatus.NOT_IMPLEMENTED)
                .body(BaseResponse.fail(501, "아직 구현되지 않은 API입니다."));
    }
}
