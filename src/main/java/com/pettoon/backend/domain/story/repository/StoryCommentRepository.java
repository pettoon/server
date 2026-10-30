package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.StoryComment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoryCommentRepository extends JpaRepository<StoryComment, Long> {
}