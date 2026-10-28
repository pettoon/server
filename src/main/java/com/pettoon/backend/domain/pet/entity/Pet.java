package com.pettoon.backend.domain.pet.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "pets")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pet extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "species", nullable = false, length = 20)
    private PetSpecies species;

    @Column(name = "breed", length = 100)
    private String breed;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false, length = 10)
    private PetGender gender;

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;

    @Column(name = "profile_image_key", nullable = false, length = 500)
    private String profileImageKey;

    public static Pet create(
            User user,
            String name,
            PetSpecies species,
            String breed,
            PetGender gender,
            LocalDate birthDate,
            String profileImageKey
    ) {
        Pet pet = new Pet();

        pet.user = user;
        pet.name = name;
        pet.species = species;
        pet.breed = breed;
        pet.gender = gender;
        pet.birthDate = birthDate;
        pet.profileImageKey = profileImageKey;

        return pet;
    }

    public void update(
            String name,
            PetGender gender,
            LocalDate birthDate,
            PetSpecies species,
            String breed
    ) {
        if (name != null) {
            this.name = name;
        }

        if (gender != null) {
            this.gender = gender;
        }

        if (birthDate != null) {
            this.birthDate = birthDate;
        }

        if (species != null) {
            this.species = species;
        }

        if (breed != null) {
            this.breed = breed;
        }
    }

    public void updateProfileImage(String profileImageKey) {
        this.profileImageKey = profileImageKey;
    }
}