
package com.pettoon.backend.domain.user.controller;

import com.pettoon.backend.domain.follow.dto.FollowerListResponse;
import com.pettoon.backend.domain.follow.dto.FollowingListResponse;
import com.pettoon.backend.domain.follow.service.FollowService;
import com.pettoon.backend.domain.user.dto.*;
import com.pettoon.backend.domain.user.service.UserProfileService;
import com.pettoon.backend.domain.user.service.UserSearchService;
import com.pettoon.backend.domain.user.service.UserWithdrawalService;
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

@Tag(name = "User", description = "사용자 마이페이지 및 프로필 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserController {

    private final UserSearchService userSearchService;
    private final FollowService followService;
    private final UserProfileService userProfileService;
    private final UserWithdrawalService userWithdrawalService;

    /*@Operation(
            summary = "활동 통계 조회",
            description = "로그인한 사용자의 웹툰 수, 스토리 수, 친구 수를 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "활동 통계 조회 성공")
    @GetMapping("/me/stats")
    public ResponseEntity<BaseResponse<UserStatsResponse>> getMyStats() {
        return notImplemented();
    }*/

    @Operation(
            summary = "회원 탈퇴",
            description = "로그인한 사용자의 계정과 관련 데이터를 삭제합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "회원 탈퇴 성공"
    )
    @DeleteMapping("/me")
    public ResponseEntity<BaseResponse<Void>> withdraw(
            @AuthenticationPrincipal Long userId
    ) {
        userWithdrawalService.withdraw(userId);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }


    @Operation(
            summary = "사용자 닉네임 검색",
            description = "반려동물 이름을 기준으로 사용자를 검색합니다. " +
                    "검색어가 없으면 본인을 제외한 전체 사용자 목록을 반환합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "사용자 검색 성공"
    )
    @GetMapping("/search")
    public ResponseEntity<BaseResponse<UserSearchResponse>> searchUsers(

            @AuthenticationPrincipal Long userId,

            @Parameter(
                    description = "반려동물 이름 검색어 (미입력 시 전체 조회)",
                    example = "초코"
            )
            @RequestParam(required = false) String nickname,

            @Parameter(
                    description = "마지막으로 조회한 사용자 ID"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회 개수 (기본 20개, 최대 100개)"
            )
            @RequestParam(required = false, defaultValue = "20") Integer size
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        userSearchService.searchUsers(
                                userId,
                                nickname,
                                cursor,
                                size
                        )
                )
        );
    }


    @Operation(
            summary = "프로필 조회",
            description = "특정 사용자의 프로필 정보와 스토리 목록을 조회합니다. " +
                    "본인 또는 맞팔로우 친구는 PUBLIC/FRIENDS 스토리를, " +
                    "그 외 사용자는 PUBLIC 스토리만 조회할 수 있습니다."
    )
    @ApiResponse(responseCode = "200", description = "프로필 조회 성공")
    @GetMapping("/{userId}/profile")
    public ResponseEntity<BaseResponse<UserProfileResponse>> getUserProfile(

            @AuthenticationPrincipal Long loginUserId,

            @Parameter(
                    description = "조회할 사용자 ID",
                    example = "12",
                    required = true
            )
            @PathVariable Long userId,

            @Parameter(
                    description = "스토리 목록 페이지네이션 커서 (최초 조회 시 생략)",
                    example = "21"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회할 스토리 수 (기본 20개, 최대 100개)",
                    example = "10"
            )
            @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        userProfileService.getUserProfile(
                                loginUserId,
                                userId,
                                cursor,
                                size
                        )
                )
        );
    }


    @Operation(
            summary = "프로필 소개 수정",
            description = "로그인한 사용자의 프로필 소개를 수정합니다. 최대 100자까지 입력할 수 있으며, 빈 문자열은 소개 삭제로 처리합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "프로필 소개 수정 성공"
    )
    @PatchMapping("/me/introduction")
    public ResponseEntity<BaseResponse<IntroductionUpdateResponse>> updateIntroduction(
            @AuthenticationPrincipal Long loginUserId,
            @Valid @RequestBody IntroductionUpdateRequest request
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        userProfileService.updateIntroduction(loginUserId, request)
                )
        );
    }



    @Operation(
            summary = "팔로워 목록 조회",
            description = "로그인한 사용자를 팔로우하는 사용자들의 반려동물 정보를 조회합니다. "
                    + "Follow ID를 기준으로 커서 기반 페이지네이션을 적용합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "팔로워 목록 조회 성공"
    )
    @GetMapping("/me/followers")
    public ResponseEntity<BaseResponse<FollowerListResponse>> getMyFollowers(

            @AuthenticationPrincipal Long userId,

            @Parameter(
                    description = "마지막으로 조회한 Follow ID (최초 조회 시 생략)",
                    example = "35"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회 개수 (기본 20개, 최대 100개)",
                    example = "20"
            )
            @RequestParam(required = false, defaultValue = "20") Integer size
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        followService.getFollowers(userId, cursor, size)
                )
        );
    }



    @Operation(
            summary = "팔로잉 목록 조회",
            description = "로그인한 사용자가 팔로우하는 사용자들의 반려동물 정보를 조회합니다. "
                    + "Follow ID를 기준으로 커서 기반 페이지네이션을 적용합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "팔로잉 목록 조회 성공"
    )
    @GetMapping("/me/following")
    public ResponseEntity<BaseResponse<FollowingListResponse>> getMyFollowing(

            @AuthenticationPrincipal Long userId,

            @Parameter(
                    description = "마지막으로 조회한 Follow ID (최초 조회 시 생략)",
                    example = "42"
            )
            @RequestParam(required = false) Long cursor,

            @Parameter(
                    description = "조회 개수 (기본 20개, 최대 100개)",
                    example = "20"
            )
            @RequestParam(required = false, defaultValue = "20") Integer size
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        followService.getFollowing(userId, cursor, size)
                )
        );
    }


    // ==================== 미구현 API 공통 처리 ====================

    private <T> ResponseEntity<BaseResponse<T>> notImplemented() {
        return ResponseEntity
                .status(HttpStatus.NOT_IMPLEMENTED)
                .body(BaseResponse.fail(501, "아직 구현되지 않은 API입니다."));
    }
}
