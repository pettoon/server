
package com.pettoon.backend.domain.pet.repository;

import com.pettoon.backend.domain.pet.entity.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PetRepository extends JpaRepository<Pet, Long> {

    boolean existsByUserId(Long userId);

    Optional<Pet> findByUserId(Long userId);

    // 댓글 작성자들의 반려동물 일괄 조회
    List<Pet> findByUserIdIn(Collection<Long> userIds);
}
