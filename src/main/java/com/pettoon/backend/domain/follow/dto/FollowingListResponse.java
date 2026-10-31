
package com.pettoon.backend.domain.follow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "팔로잉 목록 조회 응답")
public record FollowingListResponse(

        @Schema(description = "전체 팔로워 수", example = "5")
        Long followerCount,

        @Schema(description = "전체 팔로잉 수", example = "10")
        Long followingCount,

        @Schema(description = "내가 팔로우하는 사용자 목록")
        List<FollowUserResponse> following,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        Boolean hasNext,

        @Schema(
                description = "다음 페이지 조회에 사용할 Follow ID. 다음 페이지가 없으면 null",
                example = "42",
                nullable = true
        )
        Long nextCursor
) {
}
