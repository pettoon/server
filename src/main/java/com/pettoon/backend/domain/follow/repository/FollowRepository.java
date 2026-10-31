
package com.pettoon.backend.domain.follow.repository;

import com.pettoon.backend.domain.follow.entity.Follow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FollowRepository extends JpaRepository<Follow, Long> {

    // 로그인 사용자가 검색된 사용자 중 누구를 팔로우하는지 일괄 조회
    @Query("""
            SELECT f.following.id
            FROM Follow f
            WHERE f.follower.id = :userId
              AND f.following.id IN :targetUserIds
            """)
    List<Long> findFollowingUserIds(
            @Param("userId") Long userId,
            @Param("targetUserIds") List<Long> targetUserIds
    );
}
