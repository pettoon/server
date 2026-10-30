package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.StoryLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StoryLikeRepository extends JpaRepository<StoryLike, Long> {

    // 특정 사용자가 해당 스토리에 좋아요를 눌렀는지 확인
    boolean existsByStory_IdAndUser_Id(Long storyId, Long userId);

    // 특정 사용자가 누른 좋아요 조회 (좋아요 취소 시 사용)
    Optional<StoryLike> findByStory_IdAndUser_Id(Long storyId, Long userId);

    // 특정 스토리의 좋아요 수 조회
    long countByStory_Id(Long storyId);
}