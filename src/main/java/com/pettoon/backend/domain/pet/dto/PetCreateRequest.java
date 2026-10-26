package com.pettoon.backend.domain.pet.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "반려동물 등록 요청")
public record PetCreateRequest(

        @Schema(
                description = "반려동물 이름",
                example = "초코",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String name,

        @Schema(
                description = "반려동물 성별",
                example = "MALE",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String gender,

        @Schema(
                description = "반려동물 생년월일",
                example = "2023-05-15",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String birthDate,

        @Schema(
                description = "반려동물 종류",
                example = "DOG",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String species,

        @Schema(
                description = "반려동물 품종",
                example = "말티즈",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String breed,

        @Schema(
                description = "반려동물 프로필 이미지 URL",
                example = "https://example.com/pet.jpg",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED
        )
        String profileImageUrl

) {
}