package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.story.dto.StoryLikeResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryLike;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 스토리 좋아요(H-5). 두 번 눌러도, 취소를 두 번 보내도 오류 없이 현재 상태를 돌려준다. */
@Service
@RequiredArgsConstructor
@Transactional
public class StoryLikeService {

    private final StoryAccessChecker accessChecker;
    private final StoryRepository storyRepository;
    private final StoryLikeRepository storyLikeRepository;
    private final UserRepository userRepository;

    /** 볼 수 있는 스토리에만 좋아요를 누를 수 있다. 내 스토리도 가능하다. */
    public StoryLikeResponse like(Long userId, Long storyId) {
        Story story = accessChecker.requireViewable(userId, storyId);

        if (!storyLikeRepository.existsByStory_IdAndUser_Id(storyId, userId)) {
            storyLikeRepository.save(StoryLike.create(story, userRepository.getReferenceById(userId)));
            storyLikeRepository.flush();
        }
        return response(storyId, true);
    }

    /** 스토리가 지금은 볼 수 없는 범위로 바뀌었어도 내가 눌렀던 좋아요는 취소할 수 있다. */
    public StoryLikeResponse unlike(Long userId, Long storyId) {
        if (!storyRepository.existsById(storyId)) {
            throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
        }
        storyLikeRepository.deleteByStoryAndUser(storyId, userId);
        return response(storyId, false);
    }

    private StoryLikeResponse response(Long storyId, boolean liked) {
        return new StoryLikeResponse(storyId, (int) storyLikeRepository.countByStory_Id(storyId), liked);
    }
}
