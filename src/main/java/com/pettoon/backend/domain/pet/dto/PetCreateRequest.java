package com.pettoon.backend.domain.pet.dto;

import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "반려동물 등록 요청")
public record PetCreateRequest(

        @NotBlank
        @Size(max = 50)
        @Schema(
                description = "반려동물 이름",
                example = "초코",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String name,

        @NotNull
        @Schema(
                description = "반려동물 성별",
                example = "MALE",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        PetGender gender,

        @NotNull
        @Schema(
                description = "반려동물 생년월일",
                example = "2023-05-15",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        LocalDate birthDate,

        @NotNull
        @Schema(
                description = "반려동물 종류",
                example = "DOG",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        PetSpecies species,

        @Size(max = 100)
        @Schema(
                description = "반려동물 품종 (DOG/CAT 선택 시 필수)",
                example = "말티즈",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED
        )
        String breed

) {
}