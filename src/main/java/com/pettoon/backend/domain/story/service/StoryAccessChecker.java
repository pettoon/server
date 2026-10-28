package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 스토리를 볼 수 있는 사람. 내 스토리와 전체 공개(PUBLIC)는 누구나, 친구 공개(FRIENDS)는 작성자를 팔로우하는 사람만 본다.
 * 볼 수 없는 스토리는 존재 여부가 드러나지 않도록 없는 스토리와 같은 404로 처리한다.
 */
@Component
@RequiredArgsConstructor
public class StoryAccessChecker {

    private final StoryRepository storyRepository;
    private final FollowRepository followRepository;

    public Story requireViewable(Long viewerId, Long storyId) {
        Story story = storyRepository.findById(storyId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.STORY_NOT_FOUND));
        if (!canView(viewerId, story)) {
            throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
        }
        return story;
    }

    boolean canView(Long viewerId, Story story) {
        Long authorId = story.getUser().getId();
        if (authorId.equals(viewerId) || Story.PUBLIC.equals(story.getVisibility())) {
            return true;
        }
        return Story.FRIENDS.equals(story.getVisibility())
                && followRepository.existsByFollower_IdAndFollowing_Id(viewerId, authorId);
    }
}
