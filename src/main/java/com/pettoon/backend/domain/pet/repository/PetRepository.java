
package com.pettoon.backend.domain.pet.repository;

import com.pettoon.backend.domain.pet.entity.Pet;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PetRepository extends JpaRepository<Pet, Long> {

    boolean existsByUserId(Long userId);

    Optional<Pet> findByUserId(Long userId);

    // 댓글 작성자들의 반려동물 일괄 조회
    List<Pet> findByUserIdIn(Collection<Long> userIds);

    // 반려동물 이름 검색 (검색어가 없으면 전체 조회)

    @Query("""
    SELECT p
    FROM Pet p
    JOIN FETCH p.user u
    WHERE u.id <> :userId
      AND NOT EXISTS (
          SELECT ub.id
          FROM UserBlock ub
          WHERE (ub.blocker.id = :userId
                 AND ub.blocked.id = u.id)
             OR (ub.blocker.id = u.id
                 AND ub.blocked.id = :userId)
      )
      AND (:cursor IS NULL OR u.id > :cursor)
    ORDER BY u.id ASC
    """)
    List<Pet> findAllSearchPets(
            @Param("userId") Long userId,
            @Param("cursor") Long cursor,
            Pageable pageable
    );

    @Query("""
    SELECT p
    FROM Pet p
    JOIN FETCH p.user u
    WHERE u.id <> :userId
      AND LOWER(p.name) LIKE LOWER(CONCAT('%', :nickname, '%'))
      AND NOT EXISTS (
          SELECT ub.id
          FROM UserBlock ub
          WHERE (ub.blocker.id = :userId
                 AND ub.blocked.id = u.id)
             OR (ub.blocker.id = u.id
                 AND ub.blocked.id = :userId)
      )
      AND (:cursor IS NULL OR u.id > :cursor)
    ORDER BY u.id ASC
    """)
    List<Pet> searchPetsByName(
            @Param("userId") Long userId,
            @Param("nickname") String nickname,
            @Param("cursor") Long cursor,
            Pageable pageable
    );

    // 회원탈퇴 시 반려동물 삭제
    void deleteByUserId(Long userId);
}
