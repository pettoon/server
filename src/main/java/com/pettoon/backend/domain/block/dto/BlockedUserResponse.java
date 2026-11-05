
package com.pettoon.backend.domain.block.dto;

import com.pettoon.backend.domain.pet.entity.PetGender;

public record BlockedUserResponse(
        Long userId,
        String petName,
        String profileImageUrl,
        String breed,
        Integer age,
        PetGender gender
) {
}
