package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "팔로우 목록의 반려동물 정보")
public record UserFollowItemResponse(

        @Schema(description = "반려동물 ID", example = "1")
        Long petId,

        @Schema(description = "반려동물 이름", example = "두부")
        String petName,

        @Schema(
                description = "반려동물 프로필 이미지 URL",
                example = "https://example.com/pet.jpg"
        )
        String profileImageUrl,

        @Schema(description = "반려동물 성별", example = "MALE")
        String gender,

        @Schema(description = "반려동물 나이", example = "3")
        Integer age,

        @Schema(description = "반려동물 품종", example = "비숑")
        String breed,

        @Schema(description = "현재 로그인 사용자의 팔로우 여부", example = "false")
        Boolean isFollowing
) {
}