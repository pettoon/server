package com.pettoon.backend.domain.pet.repository;

import com.pettoon.backend.domain.pet.entity.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PetRepository extends JpaRepository<Pet, Long> {

    /** 사용자당 반려동물은 1마리다. */
    Optional<Pet> findByUser_Id(Long userId);
}
