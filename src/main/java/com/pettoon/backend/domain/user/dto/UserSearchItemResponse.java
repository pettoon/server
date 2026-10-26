package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "사용자 검색 결과 항목")
public record UserSearchItemResponse(

        @Schema(description = "사용자 ID", example = "12")
        Long userId,

        @Schema(description = "사용자 닉네임", example = "초코맘")
        String nickname,

        @Schema(description = "반려동물 ID", example = "8")
        Long petId,

        @Schema(description = "반려동물 이름", example = "초코")
        String petName,

        @Schema(description = "반려동물 성별", example = "MALE")
        String gender,

        @Schema(description = "반려동물 나이", example = "2")
        Integer age,

        @Schema(description = "반려동물 품종", example = "말티즈")
        String breed,

        @Schema(
                description = "반려동물 프로필 이미지 URL",
                example = "https://example.com/pet.jpg"
        )
        String profileImageUrl,

        @Schema(description = "현재 로그인 사용자의 팔로우 여부", example = "false")
        Boolean isFollowing

) {
}