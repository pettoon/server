package com.pettoon.backend.domain.pet.repository;

import com.pettoon.backend.domain.pet.entity.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PetRepository extends JpaRepository<Pet, Long> {

    boolean existsByUserId(Long userId);
}