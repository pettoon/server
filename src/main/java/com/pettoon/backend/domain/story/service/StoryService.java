package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.story.dto.*;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryComment;
import com.pettoon.backend.domain.story.entity.StoryLike;
import com.pettoon.backend.domain.story.entity.StoryVisibility;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StoryService {

    private final StoryRepository storyRepository;
    private final WebtoonRepository webtoonRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final StoryLikeRepository storyLikeRepository;
    private final StoryCommentRepository storyCommentRepository;
    private final PetRepository petRepository;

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

    @Transactional(readOnly = true)
    public MyStoryListResponse getMyStories(
            Long userId,
            String sort,
            Long cursor,
            int size
    ) {
        // 1. 정렬 기준 검증
        if (!"latest".equals(sort) && !"oldest".equals(sort)) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 2. 조회 개수 검증
        if (size < 1 || size > 100) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 3. 커서 값 검증
        if (cursor != null && cursor <= 0) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 4. 커서 스토리 조회
        LocalDateTime cursorCreatedAt = null;

        if (cursor != null) {
            Story cursorStory = storyRepository.findById(cursor)
                    .orElseThrow(() -> new CustomException(
                            CustomErrorCode.STORY_NOT_FOUND
                    ));

            // 다른 사용자의 스토리는 커서로 사용할 수 없음
            if (!cursorStory.getUser().getId().equals(userId)) {
                throw new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                );
            }

            cursorCreatedAt = cursorStory.getCreatedAt();
        }

        // 5. 다음 페이지 존재 여부 확인을 위해 size + 1개 조회
        PageRequest pageable = PageRequest.of(0, size + 1);

        List<Story> stories;

        // 6. 정렬 기준 및 커서 유무에 따라 조회
        if ("latest".equals(sort)) {
            if (cursor == null) {
                stories = storyRepository.findMyStoriesLatestFirst(
                        userId,
                        pageable
                );
            } else {
                stories = storyRepository.findMyStoriesLatest(
                        userId,
                        cursorCreatedAt,
                        cursor,
                        pageable
                );
            }
        } else {
            if (cursor == null) {
                stories = storyRepository.findMyStoriesOldestFirst(
                        userId,
                        pageable
                );
            } else {
                stories = storyRepository.findMyStoriesOldest(
                        userId,
                        cursorCreatedAt,
                        cursor,
                        pageable
                );
            }
        }

        // 7. 다음 페이지 존재 여부
        boolean hasNext = stories.size() > size;

        // 8. 실제 반환할 스토리 추출
        List<Story> pageStories = hasNext
                ? stories.subList(0, size)
                : stories;

        // 9. 응답 DTO 변환
        List<MyStoryItemResponse> storyItems = pageStories.stream()
                .map(story -> new MyStoryItemResponse(
                        story.getId(),
                        storageService.presignGet(
                                story.getWebtoon().getImageUrl()
                        ),
                        story.getCreatedAt().toString()
                ))
                .toList();

        // 10. 다음 페이지 커서 계산
        Long nextCursor = hasNext
                ? pageStories.get(pageStories.size() - 1).getId()
                : null;

        // 11. 응답 반환
        return new MyStoryListResponse(
                storyItems,
                hasNext,
                nextCursor
        );
    }

    @Transactional(readOnly = true)
    public StoryListResponse getAllStories(
            Long userId,
            Long cursor,
            int size
    ) {
        // 1. 조회 개수 검증
        if (size < 1 || size > 100) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 2. 커서 값 검증
        if (cursor != null && cursor <= 0) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 3. 커서 스토리 조회
        LocalDateTime cursorCreatedAt = null;

        if (cursor != null) {
            Story cursorStory = storyRepository.findById(cursor)
                    .orElseThrow(() -> new CustomException(
                            CustomErrorCode.STORY_NOT_FOUND
                    ));

            // 전체 공개 스토리만 커서로 사용할 수 있음
            if (cursorStory.getVisibility() != StoryVisibility.PUBLIC) {
                throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
            }

            cursorCreatedAt = cursorStory.getCreatedAt();
        }

        // 4. 다음 페이지 존재 여부 확인을 위해 size + 1개 조회
        PageRequest pageable = PageRequest.of(0, size + 1);

        List<Story> stories;

        // 5. 커서 유무에 따라 전체 공개 스토리 조회
        if (cursor == null) {
            stories = storyRepository.findPublicStoriesFirst(
                    StoryVisibility.PUBLIC,
                    pageable
            );
        } else {
            stories = storyRepository.findPublicStoriesNext(
                    StoryVisibility.PUBLIC,
                    cursorCreatedAt,
                    cursor,
                    pageable
            );
        }

        // 6. 다음 페이지 존재 여부
        boolean hasNext = stories.size() > size;

        // 7. 실제 반환할 스토리 추출
        List<Story> pageStories = hasNext
                ? stories.subList(0, size)
                : stories;

        // 8. 응답 DTO 변환
        List<StoryListItemResponse> storyItems = pageStories.stream()
                .map(story -> {
                    Webtoon webtoon = story.getWebtoon();
                    Pet pet = webtoon.getGeneration().getPet();

                    // 웹툰 이미지 URL
                    String imageUrl = storageService.presignGet(
                            webtoon.getImageUrl()
                    );

                    // 반려동물 프로필 이미지 URL
                    String profileImageUrl = pet.getProfileImageKey() == null
                            ? null
                            : storageService.presignGet(
                            pet.getProfileImageKey()
                    );

                    // 좋아요 수
                    int likeCount = Math.toIntExact(
                            storyLikeRepository.countByStory_Id(story.getId())
                    );

                    // 현재 사용자의 좋아요 여부
                    boolean isLiked = storyLikeRepository
                            .existsByStory_IdAndUser_Id(
                                    story.getId(),
                                    userId
                            );

                    return new StoryListItemResponse(
                            story.getId(),
                            pet.getId(),
                            pet.getName(),
                            profileImageUrl,
                            imageUrl,
                            story.getContent(),
                            likeCount,
                            0, // 댓글 기능은 다음 이슈에서 구현
                            isLiked,
                            story.getCreatedAt().toString()
                    );
                })
                .toList();

        // 9. 다음 페이지 커서 계산
        Long nextCursor = hasNext
                ? pageStories.get(pageStories.size() - 1).getId()
                : null;

        // 10. 응답 반환
        return new StoryListResponse(
                storyItems,
                hasNext,
                nextCursor
        );
    }




    @Transactional
    public StoryCommentCreateResponse createComment(
            Long userId,
            Long storyId,
            StoryCommentCreateRequest request
    ) {
        // 1. 스토리 조회
        Story story = storyRepository.findById(storyId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                ));

        // 2. 로그인 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.INVALID_ACCESS_TOKEN
                ));

        // 3. 댓글 작성자의 반려동물 조회
        Pet pet = petRepository.findByUserId(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.PET_NOT_FOUND
                ));

        // 4. 댓글 내용 검증 및 공백 제거
        if (request.content() == null || request.content().isBlank()) {
            throw new CustomException(
                    CustomErrorCode.STORY_COMMENT_CONTENT_INVALID
            );
        }

        String content = request.content().trim();

        if (content.length() > 1000) {
            throw new CustomException(
                    CustomErrorCode.STORY_COMMENT_CONTENT_INVALID
            );
        }

        // 5. 부모 댓글 조회 및 검증
        StoryComment parentComment = null;

        if (request.parentCommentId() != null) {

            // 잘못된 부모 댓글 ID
            if (request.parentCommentId() <= 0) {
                throw new CustomException(
                        CustomErrorCode.STORY_COMMENT_NOT_FOUND
                );
            }

            // 부모 댓글 존재 여부 확인
            parentComment = storyCommentRepository
                    .findById(request.parentCommentId())
                    .orElseThrow(() -> new CustomException(
                            CustomErrorCode.STORY_COMMENT_NOT_FOUND
                    ));

            // 부모 댓글이 현재 스토리에 속하는지 검증
            if (!parentComment.getStory().getId().equals(storyId)) {
                throw new CustomException(
                        CustomErrorCode.STORY_COMMENT_STORY_MISMATCH
                );
            }

            // 대댓글에 다시 답글을 다는 것은 허용하지 않음
            if (parentComment.getParentComment() != null) {
                throw new CustomException(
                        CustomErrorCode.STORY_COMMENT_REPLY_NOT_ALLOWED
                );
            }
        }

        // 6. 댓글 생성
        StoryComment comment = StoryComment.create(
                story,
                user,
                parentComment,
                content
        );

        // 7. 댓글 저장
        StoryComment savedComment = storyCommentRepository.save(comment);

        // 8. 반려동물 프로필 이미지 URL 변환
        String profileImageUrl = pet.getProfileImageKey() == null
                ? null
                : storageService.presignGet(
                pet.getProfileImageKey()
        );

        // 9. 응답 DTO 반환
        return new StoryCommentCreateResponse(
                savedComment.getId(),
                story.getId(),
                parentComment == null ? null : parentComment.getId(),
                user.getId(),
                pet.getName(),
                profileImageUrl,
                savedComment.getContent(),
                true,
                savedComment.getCreatedAt().toString(),
                savedComment.getUpdatedAt().toString()
        );
    }



}