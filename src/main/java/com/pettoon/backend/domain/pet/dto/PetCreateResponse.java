package com.pettoon.backend.domain.pet.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "반려동물 등록 응답")
public record PetCreateResponse(

        @Schema(description = "반려동물 ID", example = "1")
        Long petId

) {
}