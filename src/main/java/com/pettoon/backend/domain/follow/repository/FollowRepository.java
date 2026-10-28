package com.pettoon.backend.domain.follow.repository;

import com.pettoon.backend.domain.follow.entity.Follow;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FollowRepository extends JpaRepository<Follow, Long> {

    /** followerId가 followingId를 팔로우하는지 */
    boolean existsByFollower_IdAndFollowing_Id(Long followerId, Long followingId);
}
