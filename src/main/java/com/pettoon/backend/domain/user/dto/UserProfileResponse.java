package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "사용자 프로필 조회 응답")
public record UserProfileResponse(

        @Schema(description = "사용자 ID", example = "12")
        Long userId,

        @Schema(description = "반려동물 ID", example = "8")
        Long petId,

        @Schema(description = "반려동물 이름", example = "두부")
        String petName,

        @Schema(
                description = "반려동물 프로필 이미지 URL",
                example = "https://example.com/pet.jpg"
        )
        String profileImageUrl,

        @Schema(description = "반려동물 성별", example = "FEMALE")
        String gender,

        @Schema(description = "반려동물 나이", example = "3")
        Integer age,

        @Schema(description = "반려동물 품종", example = "비숑")
        String breed,

        @Schema(description = "프로필 소개글", example = "산책이랑 간식을 제일 좋아해요!")
        String introduction,

        @Schema(description = "전체 스토리 수", example = "16")
        Integer storyCount,

        @Schema(description = "팔로워 수", example = "128")
        Integer followerCount,

        @Schema(description = "팔로잉 수", example = "96")
        Integer followingCount,

        @Schema(description = "현재 사용자의 팔로우 여부", example = "false")
        Boolean isFollowing,

        @Schema(description = "본인 프로필 여부", example = "false")
        Boolean isOwner,

        @Schema(description = "프로필 스토리 목록")
        List<UserProfileStoryResponse> stories,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        Boolean hasNext,

        @Schema(
                description = "다음 페이지 조회 커서",
                example = "21",
                nullable = true
        )
        Long nextCursor

) {
}