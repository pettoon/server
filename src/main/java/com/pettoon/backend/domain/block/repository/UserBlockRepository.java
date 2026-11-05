
package com.pettoon.backend.domain.block.repository;

import com.pettoon.backend.domain.block.entity.UserBlock;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserBlockRepository extends JpaRepository<UserBlock, Long> {

    // 이미 차단한 사용자인지 확인
    boolean existsByBlocker_IdAndBlocked_Id(
            Long blockerId,
            Long blockedId
    );

    // 특정 사용자 차단 관계 조회 (차단 해제)
    Optional<UserBlock> findByBlocker_IdAndBlocked_Id(
            Long blockerId,
            Long blockedId
    );

    // 내가 차단한 사용자 목록
    @EntityGraph(attributePaths = "blocked")
    List<UserBlock> findByBlocker_IdOrderByCreatedAtDesc(
            Long blockerId
    );

    // 두 사용자 사이에 어느 한쪽이라도 차단했는지 확인
    boolean existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
            Long blockerId1,
            Long blockedId1,
            Long blockerId2,
            Long blockedId2
    );

    // 회원탈퇴 시 관련 차단 관계 삭제
    void deleteByBlocker_IdOrBlocked_Id(
            Long blockerId,
            Long blockedId
    );
}
