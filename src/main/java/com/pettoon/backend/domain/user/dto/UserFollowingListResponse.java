package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내가 팔로우하는 반려동물 목록")
public record UserFollowingListResponse(

        @Schema(description = "내가 팔로우하는 반려동물 목록")
        List<UserFollowItemResponse> following
) {
}