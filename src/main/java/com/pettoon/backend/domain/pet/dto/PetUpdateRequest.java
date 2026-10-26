package com.pettoon.backend.domain.pet.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "반려동물 정보 수정 요청")
public record PetUpdateRequest(

        @Schema(description = "반려동물 이름", example = "초코")
        String name,

        @Schema(description = "반려동물 성별", example = "FEMALE")
        String gender,

        @Schema(description = "반려동물 생년월일", example = "2023-05-15")
        String birthDate,

        @Schema(description = "반려동물 종류", example = "DOG")
        String species,

        @Schema(description = "반려동물 품종", example = "푸들")
        String breed,

        @Schema(
                description = "반려동물 프로필 이미지 URL",
                example = "https://example.com/pet.jpg"
        )
        String profileImageUrl

) {
}