
package com.pettoon.backend.domain.follow.repository;

import com.pettoon.backend.domain.follow.entity.Follow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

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


    // 이미 팔로우하고 있는지 확인
    boolean existsByFollower_IdAndFollowing_Id(
            Long followerId,
            Long followingId
    );

    // 언팔로우할 팔로우 관계 조회
    Optional<Follow> findByFollower_IdAndFollowing_Id(
            Long followerId,
            Long followingId
    );

    // 나를 팔로우하는 사용자 목록 조회
    @Query("""
            SELECT f
            FROM Follow f
            WHERE f.following.id = :userId
              AND (:cursor IS NULL OR f.id > :cursor)
            ORDER BY f.id ASC
            """)
    List<Follow> findFollowers(
            @Param("userId") Long userId,
            @Param("cursor") Long cursor,
            Pageable pageable
    );

    // 내가 팔로우하는 사용자 목록 조회
    @Query("""
            SELECT f
            FROM Follow f
            WHERE f.follower.id = :userId
              AND (:cursor IS NULL OR f.id > :cursor)
            ORDER BY f.id ASC
            """)
    List<Follow> findFollowing(
            @Param("userId") Long userId,
            @Param("cursor") Long cursor,
            Pageable pageable
    );

    // 전체 팔로워 수
    long countByFollowing_Id(Long userId);

    // 전체 팔로잉 수
    long countByFollower_Id(Long userId);

    // 회원탈퇴 시 팔로워 및 팔로잉 관계 모두 삭제
    @Modifying
    @Query("""
    DELETE FROM Follow f
    WHERE f.follower.id = :userId
       OR f.following.id = :userId
    """)
    int deleteForWithdrawal(@Param("userId") Long userId);


    // 사용자 차단 시 양방향 팔로우 관계 삭제
    @Modifying
    @Query("""
            DELETE FROM Follow f
            WHERE (f.follower.id = :userId
                   AND f.following.id = :targetUserId)
               OR (f.follower.id = :targetUserId
                   AND f.following.id = :userId)
            """)
    int deleteBothDirections(
            @Param("userId") Long userId,
            @Param("targetUserId") Long targetUserId
    );

}
