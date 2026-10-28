package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.StoryLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface StoryLikeRepository extends JpaRepository<StoryLike, Long> {

    boolean existsByStory_IdAndUser_Id(Long storyId, Long userId);

    long countByStory_Id(Long storyId);

    /** 좋아요를 취소한다. 지운 행 수(0 또는 1)를 돌려준다. */
    @Modifying
    @Query("delete from StoryLike l where l.story.id = :storyId and l.user.id = :userId")
    int deleteByStoryAndUser(@Param("storyId") Long storyId, @Param("userId") Long userId);

    /** 스토리 여러 개의 좋아요 수 (피드용). 좋아요가 없는 스토리는 결과에 없다. */
    @Query("select l.story.id as storyId, count(l) as total from StoryLike l "
            + "where l.story.id in :storyIds group by l.story.id")
    List<StoryCount> countByStories(@Param("storyIds") Collection<Long> storyIds);

    /** 이 사용자가 좋아요한 스토리 ID들 (피드의 isLiked용) */
    @Query("select l.story.id from StoryLike l where l.user.id = :userId and l.story.id in :storyIds")
    List<Long> findLikedStoryIds(@Param("userId") Long userId, @Param("storyIds") Collection<Long> storyIds);
}
