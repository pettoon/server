package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "팔로워 목록 조회 응답")
public record UserFollowerListResponse(

        @Schema(description = "나를 팔로우하는 반려동물 목록")
        List<UserFollowItemResponse> followers
) {
}