
package com.pettoon.backend.domain.follow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "팔로워 및 팔로잉 사용자 정보")
public record FollowUserResponse(

        @Schema(description = "사용자 ID", example = "4")
        Long userId,

        @Schema(description = "반려동물 ID", example = "3")
        Long petId,

        @Schema(description = "반려동물 이름", example = "초코")
        String petName,

        @Schema(
                description = "반려동물 프로필 이미지 URL",
                example = "https://example.com/choco.jpg",
                nullable = true
        )
        String profileImageUrl,

        @Schema(description = "반려동물 성별", example = "MALE")
        String gender,

        @Schema(description = "반려동물 나이", example = "3")
        Integer age,

        @Schema(description = "반려동물 품종", example = "비숑")
        String breed,

        @Schema(
                description = "현재 로그인 사용자가 해당 사용자를 팔로우하고 있는지 여부",
                example = "true"
        )
        Boolean isFollowing
) {
}
