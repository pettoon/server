package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.story.dto.StoryCreateRequest;
import com.pettoon.backend.domain.story.dto.StoryCreateResponse;
import com.pettoon.backend.domain.story.dto.StoryUpdateRequest;
import com.pettoon.backend.domain.story.dto.StoryUpdateResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryLike;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StoryService {

    private final StoryRepository storyRepository;
    private final WebtoonRepository webtoonRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final StoryLikeRepository storyLikeRepository;

    @Transactional
    public StoryCreateResponse createStory(
            Long userId,
            StoryCreateRequest request
    ) {
        // 1. 로그인 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.INVALID_ACCESS_TOKEN
                ));

        // 2. 웹툰 조회 및 소유권 검증
        Webtoon webtoon = webtoonRepository
                .findByIdAndUser_Id(request.webtoonId(), userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.WEBTOON_NOT_FOUND
                ));

        // 3. 스토리 생성
        Story story = Story.create(
                user,
                webtoon,
                request.content(),
                request.visibility()
        );

        // 4. 스토리 저장
        Story savedStory = storyRepository.save(story);

        // 5. 웹툰 이미지 URL 변환
        String imageUrl = storageService.presignGet(
                webtoon.getImageUrl()
        );

        // 6. 응답 DTO 반환
        return new StoryCreateResponse(
                savedStory.getId(),
                webtoon.getId(),
                imageUrl,
                savedStory.getVisibility().name(),
                savedStory.getCreatedAt().toString()
        );
    }


    @Transactional
    public StoryUpdateResponse updateStory(
            Long userId,
            Long storyId,
            StoryUpdateRequest request
    ) {
        // 1. 스토리 조회
        Story story = storyRepository.findById(storyId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                ));

        // 2. 작성자 권한 검증
        if (!story.getUser().getId().equals(userId)) {
            throw new CustomException(
                    CustomErrorCode.STORY_UPDATE_ACCESS_DENIED
            );
        }

        // 3. 스토리 수정
        story.update(
                request.content(),
                request.visibility()
        );

        // 변경 사항을 DB에 반영하고 updatedAt 갱신
        storyRepository.flush();

        // 4. 웹툰 이미지 URL 변환
        Webtoon webtoon = story.getWebtoon();

        String imageUrl = storageService.presignGet(
                webtoon.getImageUrl()
        );

        // 5. 응답 DTO 반환
        return new StoryUpdateResponse(
                story.getId(),
                webtoon.getId(),
                imageUrl,
                story.getContent(),
                story.getVisibility().name(),
                story.getUpdatedAt().toString()
        );
    }


    @Transactional
    public void deleteStory(Long userId, Long storyId) {

        // 1. 스토리 조회
        Story story = storyRepository.findById(storyId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                ));

        // 2. 작성자 권한 검증
        if (!story.getUser().getId().equals(userId)) {
            throw new CustomException(
                    CustomErrorCode.STORY_DELETE_ACCESS_DENIED
            );
        }

        // 3. 스토리 삭제
        storyRepository.delete(story);
    }

    @Transactional
    public void likeStory(Long userId, Long storyId) {

        // 1. 스토리 존재 여부 확인
        Story story = storyRepository.findById(storyId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                ));

        // 2. 중복 좋아요 확인
        if (storyLikeRepository.existsByStory_IdAndUser_Id(storyId, userId)) {
            throw new CustomException(
                    CustomErrorCode.STORY_LIKE_ALREADY_EXISTS
            );
        }

        // 3. 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.INVALID_ACCESS_TOKEN
                ));

        // 4. 좋아요 생성 및 저장
        StoryLike storyLike = StoryLike.create(story, user);

        storyLikeRepository.save(storyLike);
    }

    @Transactional
    public void unlikeStory(Long userId, Long storyId) {

        // 1. 스토리 존재 여부 확인
        storyRepository.findById(storyId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                ));

        // 2. 사용자가 등록한 좋아요 조회
        StoryLike storyLike = storyLikeRepository
                .findByStory_IdAndUser_Id(storyId, userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.STORY_LIKE_NOT_FOUND
                ));

        // 3. 좋아요 삭제
        storyLikeRepository.delete(storyLike);
    }

}