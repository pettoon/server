package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.StoryComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface StoryCommentRepository extends JpaRepository<StoryComment, Long> {

    /** 스토리 여러 개의 댓글 수(답글 포함, 피드용). 댓글이 없는 스토리는 결과에 없다. */
    @Query("select c.story.id as storyId, count(c) as total from StoryComment c "
            + "where c.story.id in :storyIds group by c.story.id")
    List<StoryCount> countByStories(@Param("storyIds") Collection<Long> storyIds);
}
