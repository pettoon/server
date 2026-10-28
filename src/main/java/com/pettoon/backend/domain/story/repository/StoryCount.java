package com.pettoon.backend.domain.story.repository;

/** 스토리별 개수(좋아요 수, 댓글 수) 집계 결과 */
public interface StoryCount {

    Long getStoryId();

    long getTotal();
}
