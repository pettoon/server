package com.pettoon.backend.domain.pet.repository;

import com.pettoon.backend.domain.pet.entity.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PetRepository extends JpaRepository<Pet, Long> {

    boolean existsByUserId(Long userId);

    Optional<Pet> findByUserId(Long userId);
}