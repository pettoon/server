
package com.pettoon.backend.domain.block.dto;

import com.pettoon.backend.domain.pet.entity.PetGender;
import io.swagger.v3.oas.annotations.media.Schema;

public record BlockedUserResponse(

        @Schema(description = "차단한 사용자 ID", example = "4")
        Long userId,

        @Schema(description = "차단한 사용자의 반려동물 이름", example = "초코")
        String petName,

        @Schema(
                description = "반려동물 프로필 이미지 URL",
                example = "https://example.com/profile/choco.jpg"
        )
        String profileImageUrl,

        @Schema(description = "반려동물 견종", example = "말티즈")
        String breed,

        @Schema(description = "반려동물 나이", example = "3")
        Integer age,

        @Schema(description = "반려동물 성별", example = "MALE")
        PetGender gender

) {
}
