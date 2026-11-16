package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.service.NotificationService;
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
import com.pettoon.backend.global.storage.ThumbnailKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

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
    private final UserBlockRepository userBlockRepository;
    private final NotificationService notificationService;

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

        // 3. 원본 사진 비공개 여부 (기본값 false = 공개)
        boolean sourceImagesPrivate =
                Boolean.TRUE.equals(request.sourceImagesPrivate());

        // 4. 스토리 생성
        Story story = Story.create(
                user,
                webtoon,
                request.content(),
                request.visibility(),
                sourceImagesPrivate
        );

        // 5. 스토리 저장
        Story savedStory = storyRepository.save(story);

        // 6. 웹툰 이미지 URL 변환
        String imageUrl = storageService.presignGet(
                webtoon.getImageUrl()
        );

        // 7. 응답 DTO 반환
        return new StoryCreateResponse(
                savedStory.getId(),
                webtoon.getId(),
                imageUrl,
                savedStory.getVisibility().name(),
                savedStory.isSourceImagesPrivate(),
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
                request.visibility(),
                request.sourceImagesPrivate()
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
                story.isSourceImagesPrivate(),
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

        // 차단 관계 사용자 간 좋아요 등록 제한
        Long storyAuthorId = story.getUser().getId();

        if (!userId.equals(storyAuthorId)
                && userBlockRepository
                .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                        userId,
                        storyAuthorId,
                        storyAuthorId,
                        userId
                )) {
            throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
        }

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

        // 5. 좋아요 알림 생성
        notificationService.createNotification(
                story.getUser(),
                user,
                story,
                NotificationType.LIKE,
                null
        );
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
                                ThumbnailKeys.display(
                                        story.getWebtoon().getImageUrl(),
                                        story.getWebtoon().getThumbnailKey())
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
    public StoryListItemResponse getStoryDetail(Long userId, Long storyId) {

        // 1. 스토리 조회
        Story story = storyRepository.findById(storyId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                ));

        Long storyAuthorId = story.getUser().getId();

        // 2. 작성자 본인이 아닌 경우 접근 권한 검증
        if (!storyAuthorId.equals(userId)) {

            // 차단 관계 확인
            boolean isBlocked = userBlockRepository
                    .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                            userId,
                            storyAuthorId,
                            storyAuthorId,
                            userId
                    );

            if (isBlocked) {
                throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
            }

            // 친구 공개 스토리 접근 권한 확인
            if (story.getVisibility() == StoryVisibility.FRIENDS) {

                boolean canView = storyRepository.existsAccessibleFriendStory(
                        userId,
                        storyId,
                        StoryVisibility.FRIENDS
                );

                if (!canView) {
                    throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
                }
            } else if (story.getVisibility() != StoryVisibility.PUBLIC) {
                throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
            }
        }

        // 3. 웹툰 및 반려동물 조회
        Webtoon webtoon = story.getWebtoon();
        Pet pet = webtoon.getGeneration().getPet();

        // 4. 웹툰 이미지 URL 변환
        String imageUrl = storageService.presignGet(
                webtoon.getImageUrl()
        );

        // 5. 반려동물 프로필 이미지 URL 변환
        String profileImageUrl = pet.getProfileImageKey() == null
                ? null
                : storageService.presignGet(
                        ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

        // 6. 좋아요 수 조회
        int likeCount = Math.toIntExact(
                storyLikeRepository.countByStory_Id(storyId)
        );

        // 7. 댓글 수 조회
        int commentCount = Math.toIntExact(
                storyCommentRepository.countByStory_Id(storyId)
        );

        // 8. 현재 사용자의 좋아요 여부
        boolean isLiked = storyLikeRepository
                .existsByStory_IdAndUser_Id(storyId, userId);


        // 9. 응답 DTO 반환
        return new StoryListItemResponse(
                story.getId(),
                storyAuthorId,
                pet.getId(),
                pet.getName(),
                profileImageUrl,
                imageUrl,
                story.isSourceImagesPrivate(),
                getSourceImageUrls(story),
                story.getContent(),
                likeCount,
                commentCount,
                isLiked,
                story.getCreatedAt().toString()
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

            // 차단 관계인 사용자의 스토리는 커서로 사용할 수 없음
            Long storyUserId = cursorStory.getUser().getId();

            if (userBlockRepository
                    .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                            userId,
                            storyUserId,
                            storyUserId,
                            userId
                    )) {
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
                    userId,
                    StoryVisibility.PUBLIC,
                    pageable
            );
        } else {
            stories = storyRepository.findPublicStoriesNext(
                    userId,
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
                            ThumbnailKeys.display(webtoon.getImageUrl(), webtoon.getThumbnailKey())
                    );

                    // 반려동물 프로필 이미지 URL
                    String profileImageUrl = pet.getProfileImageKey() == null
                            ? null
                            : storageService.presignGet(
                                    ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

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
                            story.getUser().getId(),
                            pet.getId(),
                            pet.getName(),
                            profileImageUrl,
                            imageUrl,
                            story.isSourceImagesPrivate(),
                            getSourceImageUrls(story),
                            story.getContent(),
                            likeCount,
                            Math.toIntExact(
                                    storyCommentRepository.countByStory_Id(story.getId())
                            ),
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

    @Transactional(readOnly = true)
    public StoryListResponse getFriendStories(
            Long userId,
            Long cursor,
            int size
    ) {
        // 1. 조회 개수 및 커서 검증
        if (size < 1 || size > 100) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        if (cursor != null && cursor <= 0) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 2. 커서 스토리 조회 및 접근 권한 검증
        LocalDateTime cursorCreatedAt = null;

        if (cursor != null) {
            Story cursorStory = storyRepository.findById(cursor)
                    .orElseThrow(() -> new CustomException(
                            CustomErrorCode.STORY_NOT_FOUND
                    ));

            // 현재 사용자가 접근할 수 있는 친구 공개 스토리인지 확인
            if (!storyRepository.existsAccessibleFriendStory(
                    userId,
                    cursor,
                    StoryVisibility.FRIENDS
            )) {
                throw new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                );
            }

            cursorCreatedAt = cursorStory.getCreatedAt();
        }

        // 3. 다음 페이지 존재 여부 확인을 위해 size + 1개 조회
        PageRequest pageable = PageRequest.of(0, size + 1);

        List<Story> stories;

        if (cursor == null) {
            stories = storyRepository.findFriendStoriesFirst(
                    userId,
                    StoryVisibility.FRIENDS,
                    pageable
            );
        } else {
            stories = storyRepository.findFriendStoriesNext(
                    userId,
                    StoryVisibility.FRIENDS,
                    cursorCreatedAt,
                    cursor,
                    pageable
            );
        }

        // 4. 다음 페이지 존재 여부
        boolean hasNext = stories.size() > size;

        // 5. 실제 반환할 스토리 추출
        List<Story> pageStories = hasNext
                ? stories.subList(0, size)
                : stories;

        // 6. 응답 DTO 변환
        List<StoryListItemResponse> storyItems = pageStories.stream()
                .map(story -> {
                    Webtoon webtoon = story.getWebtoon();
                    Pet pet = webtoon.getGeneration().getPet();

                    // 웹툰 이미지 URL
                    String imageUrl = storageService.presignGet(
                            ThumbnailKeys.display(webtoon.getImageUrl(), webtoon.getThumbnailKey())
                    );

                    // 반려동물 프로필 이미지 URL
                    String profileImageUrl = pet.getProfileImageKey() == null
                            ? null
                            : storageService.presignGet(
                                    ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

                    // 좋아요 수
                    int likeCount = Math.toIntExact(
                            storyLikeRepository.countByStory_Id(
                                    story.getId()
                            )
                    );

                    // 댓글 수
                    int commentCount = Math.toIntExact(
                            storyCommentRepository.countByStory_Id(
                                    story.getId()
                            )
                    );

                    // 현재 사용자의 좋아요 여부
                    boolean isLiked = storyLikeRepository
                            .existsByStory_IdAndUser_Id(
                                    story.getId(),
                                    userId
                            );


                    return new StoryListItemResponse(
                            story.getId(),
                            story.getUser().getId(),
                            pet.getId(),
                            pet.getName(),
                            profileImageUrl,
                            imageUrl,
                            story.isSourceImagesPrivate(),
                            getSourceImageUrls(story),
                            story.getContent(),
                            likeCount,
                            commentCount,
                            isLiked,
                            story.getCreatedAt().toString()
                    );

                })
                .toList();

        // 7. 다음 페이지 커서 계산
        Long nextCursor = hasNext
                ? pageStories.get(pageStories.size() - 1).getId()
                : null;

        // 8. 응답 반환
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

        // 차단 관계 사용자 간 댓글 작성 제한
        Long storyAuthorId = story.getUser().getId();

        if (!userId.equals(storyAuthorId)
                && userBlockRepository
                .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                        userId,
                        storyAuthorId,
                        storyAuthorId,
                        userId
                )) {
            throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
        }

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

            // 차단 관계인 사용자의 댓글에는 대댓글 작성 불가
            Long parentAuthorId = parentComment.getUser().getId();

            if (!userId.equals(parentAuthorId)
                    && userBlockRepository
                    .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                            userId,
                            parentAuthorId,
                            parentAuthorId,
                            userId
                    )) {
                throw new CustomException(
                        CustomErrorCode.STORY_COMMENT_NOT_FOUND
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

        // 8. 댓글 알림 생성
        notificationService.createNotification(
                story.getUser(),
                user,
                story,
                NotificationType.COMMENT,
                content
        );

        // 9. 반려동물 프로필 이미지 URL 변환
        String profileImageUrl = pet.getProfileImageKey() == null
                ? null
                : storageService.presignGet(
                        ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

        // 10. 응답 DTO 반환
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


    @Transactional(readOnly = true)
    public StoryCommentListResponse getComments(
            Long userId,
            Long storyId,
            Long cursor,
            Integer size
    ) {
        // 1. 스토리 존재 여부 확인
        if (!storyRepository.existsById(storyId)) {
            throw new CustomException(CustomErrorCode.STORY_NOT_FOUND);
        }

        // 2. 페이지 크기 검증
        int pageSize = size == null ? 20 : size;

        if (pageSize < 1 || pageSize > 100) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 3. 일반 댓글 조회 (size + 1개)
        List<StoryComment> rootComments;

        if (cursor == null) {
            rootComments = storyCommentRepository.findRootCommentsFirst(
                    storyId,
                    userId,
                    PageRequest.of(0, pageSize + 1)
            );
        } else {
            if (cursor <= 0) {
                throw new CustomException(CustomErrorCode.INVALID_INPUT);
            }

            StoryComment cursorComment = storyCommentRepository.findById(cursor)
                    .orElseThrow(() -> new CustomException(
                            CustomErrorCode.STORY_COMMENT_NOT_FOUND
                    ));

            // 커서가 해당 스토리의 일반 댓글인지 확인
            if (!cursorComment.getStory().getId().equals(storyId)) {
                throw new CustomException(
                        CustomErrorCode.STORY_COMMENT_STORY_MISMATCH
                );
            }

            if (cursorComment.getParentComment() != null) {
                throw new CustomException(CustomErrorCode.INVALID_INPUT);
            }

            // 차단 관계인 사용자의 댓글은 커서로 사용할 수 없음
            Long commentAuthorId = cursorComment.getUser().getId();

            if (userBlockRepository
                    .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                            userId,
                            commentAuthorId,
                            commentAuthorId,
                            userId
                    )) {
                throw new CustomException(
                        CustomErrorCode.STORY_COMMENT_NOT_FOUND
                );
            }

            rootComments = storyCommentRepository.findRootCommentsNext(
                    storyId,
                    userId,
                    cursorComment.getCreatedAt(),
                    cursorComment.getId(),
                    PageRequest.of(0, pageSize + 1)
            );
        }

        // 4. 다음 페이지 존재 여부
        boolean hasNext = rootComments.size() > pageSize;

        List<StoryComment> pageComments = rootComments.stream()
                .limit(pageSize)
                .toList();

        if (pageComments.isEmpty()) {
            return new StoryCommentListResponse(
                    List.of(),
                    false,
                    null
            );
        }

        // 5. 일반 댓글 ID 추출
        List<Long> parentIds = pageComments.stream()
                .map(StoryComment::getId)
                .toList();

        // 6. 대댓글 일괄 조회
        List<StoryComment> replies =
                storyCommentRepository.findRepliesByParentIds(
                        parentIds,
                        userId
                );

        // 7. 댓글 작성자 ID 수집
        List<Long> userIds = new ArrayList<>();

        for (StoryComment comment : pageComments) {
            userIds.add(comment.getUser().getId());
        }

        for (StoryComment reply : replies) {
            userIds.add(reply.getUser().getId());
        }

        // 8. 반려동물 일괄 조회
        Map<Long, Pet> petMap = petRepository.findByUserIdIn(
                userIds.stream().distinct().toList()
        ).stream().collect(Collectors.toMap(
                pet -> pet.getUser().getId(),
                pet -> pet
        ));

        // 9. 대댓글을 부모 댓글 ID별로 그룹화
        Map<Long, List<StoryComment>> replyMap = replies.stream()
                .collect(Collectors.groupingBy(
                        reply -> reply.getParentComment().getId()
                ));

        // 10. 일반 댓글 응답 생성
        List<StoryCommentItemResponse> commentResponses = new ArrayList<>();

        for (StoryComment comment : pageComments) {

            Long authorId = comment.getUser().getId();
            Pet pet = petMap.get(authorId);

            String nickname = pet == null ? null : pet.getName();

            String profileImageUrl = pet == null
                    || pet.getProfileImageKey() == null
                    ? null
                    : storageService.presignGet(
                            ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

            List<StoryCommentReplyResponse> replyResponses = new ArrayList<>();

            for (StoryComment reply : replyMap.getOrDefault(
                    comment.getId(),
                    Collections.emptyList()
            )) {
                Long replyAuthorId = reply.getUser().getId();
                Pet replyPet = petMap.get(replyAuthorId);

                String replyNickname = replyPet == null
                        ? null
                        : replyPet.getName();

                String replyProfileImageUrl = replyPet == null
                        || replyPet.getProfileImageKey() == null
                        ? null
                        : storageService.presignGet(
                                ThumbnailKeys.display(replyPet.getProfileImageKey(), replyPet.getProfileThumbnailKey()));

                replyResponses.add(new StoryCommentReplyResponse(
                        reply.getId(),
                        comment.getId(),
                        replyAuthorId,
                        replyNickname,
                        replyProfileImageUrl,
                        reply.getContent(),
                        replyAuthorId.equals(userId),
                        reply.getCreatedAt().toString(),
                        reply.getUpdatedAt().toString()
                ));
            }

            commentResponses.add(new StoryCommentItemResponse(
                    comment.getId(),
                    authorId,
                    nickname,
                    profileImageUrl,
                    comment.getContent(),
                    null,
                    replyResponses.size(),
                    authorId.equals(userId),
                    comment.getCreatedAt().toString(),
                    comment.getUpdatedAt().toString(),
                    replyResponses
            ));
        }

        // 11. 다음 페이지 커서
        Long nextCursor = hasNext
                ? pageComments.get(pageComments.size() - 1).getId()
                : null;

        return new StoryCommentListResponse(
                commentResponses,
                hasNext,
                nextCursor
        );
    }

    private List<String> getSourceImageUrls(Story story) {

        // 1. 원본 사진 비공개라면 빈 목록 반환
        if (story.isSourceImagesPrivate()) {
            return List.of();
        }

        // 2. 웹툰 생성에 사용한 원본 사진 조회
        Webtoon webtoon = story.getWebtoon();

        List<String> sourceImageKeys =
                webtoon.getGeneration().getSourceImageUrls();

        // 3. 원본 사진이 없다면 빈 목록 반환
        if (sourceImageKeys == null || sourceImageKeys.isEmpty()) {
            return List.of();
        }

        // 4. 원본 사진 파일 키를 접근 가능한 URL로 변환
        return sourceImageKeys.stream()
                .map(storageService::presignGet)
                .toList();
    }


}