package com.pettoon.backend.domain.pet.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PetThumbnailTest {

    private static Pet pet(String imageKey) {
        return Pet.create(null, "초코", PetSpecies.DOG, "믹스", PetGender.MALE, LocalDate.of(2020, 1, 1), imageKey);
    }

    @Test
    void 새로_만든_반려동물은_축소본이_없다() {
        assertThat(pet("pets/a.jpg").getProfileThumbnailKey()).isNull();
    }

    @Test
    void 축소본_키를_저장한다() {
        Pet pet = pet("pets/a.jpg");

        pet.updateProfileThumbnail("pets/a-thumb.jpg");

        assertThat(pet.getProfileThumbnailKey()).isEqualTo("pets/a-thumb.jpg");
    }

    @Test
    void 프로필_사진을_바꾸면_이전_축소본_키는_지워진다() {
        Pet pet = pet("pets/a.jpg");
        pet.updateProfileThumbnail("pets/a-thumb.jpg");

        pet.updateProfileImage("pets/b.jpg");

        assertThat(pet.getProfileImageKey()).isEqualTo("pets/b.jpg");
        assertThat(pet.getProfileThumbnailKey()).isNull();
    }
}
