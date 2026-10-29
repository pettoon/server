package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.Story;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoryRepository extends JpaRepository<Story, Long> {
}