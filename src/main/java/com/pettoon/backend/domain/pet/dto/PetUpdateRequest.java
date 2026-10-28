package com.pettoon.backend.domain.pet.dto;

import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "반려동물 정보 수정 요청")
public record PetUpdateRequest(

        @Schema(description = "반려동물 이름", example = "초코")
        @Size(min = 1, max = 50)
        String name,

        @Schema(description = "반려동물 성별", example = "FEMALE")
        PetGender gender,

        @Schema(description = "반려동물 생년월일", example = "2023-05-15")
        @PastOrPresent
        LocalDate birthDate,

        @Schema(description = "반려동물 종류", example = "DOG")
        PetSpecies species,

        @Schema(description = "반려동물 품종", example = "푸들")
        @Size(max = 100)
        String breed

) {
}