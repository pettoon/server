
package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryVisibility;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.dto.IntroductionUpdateRequest;
import com.pettoon.backend.domain.user.dto.IntroductionUpdateResponse;
import com.pettoon.backend.domain.user.dto.UserProfileResponse;
import com.pettoon.backend.domain.user.dto.UserProfileStoryResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.ThumbnailKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final FollowRepository followRepository;
    private final StoryRepository storyRepository;
    private final StorageService storageService;
    private final UserBlockRepository userBlockRepository;

    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfile(
            Long loginUserId,
            Long targetUserId,
            Long cursor,
            Integer size
    ) {
        // 1. 페이지 크기 및 커서 검증
        int pageSize = size == null ? 20 : size;

        if (pageSize < 1 || pageSize > 100) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        if (cursor != null && cursor <= 0) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 2. 조회 대상 사용자 확인
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.USER_NOT_FOUND
                ));

        // 차단 관계 사용자 간 프로필 접근 제한
        if (!loginUserId.equals(targetUserId)
                && userBlockRepository
                .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                        loginUserId,
                        targetUserId,
                        targetUserId,
                        loginUserId
                )) {
            throw new CustomException(CustomErrorCode.USER_NOT_FOUND);
        }

        // 3. 반려동물 조회
        Pet pet = petRepository.findByUserId(targetUserId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.PET_NOT_FOUND
                ));

        // 4. 본인 여부 및 팔로우 관계 확인
        boolean isOwner = loginUserId.equals(targetUserId);

        boolean isFollowing = !isOwner
                && followRepository.existsByFollower_IdAndFollowing_Id(
                loginUserId, targetUserId
        );

        boolean isFollowedByTarget = !isOwner
                && followRepository.existsByFollower_IdAndFollowing_Id(
                targetUserId, loginUserId
        );

        // 본인 또는 맞팔 친구인 경우 FRIENDS 스토리 조회 가능
        boolean canViewFriends = isOwner
                || (isFollowing && isFollowedByTarget);

        // 5. 팔로워 및 팔로잉 수
        int followerCount = Math.toIntExact(
                followRepository.countByFollowing_Id(targetUserId)
        );

        int followingCount = Math.toIntExact(
                followRepository.countByFollower_Id(targetUserId)
        );

        // 6. 조회 가능한 스토리 수
        int storyCount = Math.toIntExact(
                storyRepository.countVisibleProfileStories(
                        targetUserId,
                        canViewFriends,
                        StoryVisibility.PUBLIC
                )
        );

        // 7. 커서 스토리 확인
        LocalDateTime cursorCreatedAt = null;

        if (cursor != null) {
            Story cursorStory = storyRepository.findById(cursor)
                    .orElseThrow(() -> new CustomException(
                            CustomErrorCode.STORY_NOT_FOUND
                    ));

            boolean belongsToTarget =
                    cursorStory.getUser().getId().equals(targetUserId);

            boolean isVisible = canViewFriends
                    || cursorStory.getVisibility() == StoryVisibility.PUBLIC;

            if (!belongsToTarget || !isVisible) {
                throw new CustomException(
                        CustomErrorCode.STORY_NOT_FOUND
                );
            }

            cursorCreatedAt = cursorStory.getCreatedAt();
        }

        // 8. 스토리 목록 조회 (size + 1)
        List<Story> stories;

        if (cursor == null) {
            stories = storyRepository.findProfileStoriesFirst(
                    targetUserId,
                    canViewFriends,
                    StoryVisibility.PUBLIC,
                    PageRequest.of(0, pageSize + 1)
            );
        } else {
            stories = storyRepository.findProfileStoriesNext(
                    targetUserId,
                    canViewFriends,
                    StoryVisibility.PUBLIC,
                    cursorCreatedAt,
                    cursor,
                    PageRequest.of(0, pageSize + 1)
            );
        }

        // 9. 다음 페이지 여부
        boolean hasNext = stories.size() > pageSize;

        List<Story> pageStories = hasNext
                ? stories.subList(0, pageSize)
                : stories;

        // 10. 스토리 응답 변환
        List<UserProfileStoryResponse> storyResponses =
                pageStories.stream()
                        .map(story -> new UserProfileStoryResponse(
                                story.getId(),
                                storageService.presignGet(
                                        ThumbnailKeys.display(
                                                story.getWebtoon().getImageUrl(),
                                                story.getWebtoon().getThumbnailKey())
                                ),
                                story.getCreatedAt().toString()
                        ))
                        .toList();

        Long nextCursor = hasNext
                ? pageStories.get(pageStories.size() - 1).getId()
                : null;

        // 11. 반려동물 프로필 이미지 URL
        String profileImageUrl = pet.getProfileImageKey() == null
                ? null
                : storageService.presignGet(
                        ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

        // 12. 반려동물 나이
        Integer age = pet.getBirthDate() == null
                ? null
                : Period.between(
                pet.getBirthDate(),
                LocalDate.now()
        ).getYears();

        // 13. 최종 응답
        return new UserProfileResponse(
                user.getId(),
                pet.getId(),
                pet.getName(),
                profileImageUrl,
                pet.getGender().name(),
                age,
                pet.getBreed(),
                user.getIntroduction(),
                storyCount,
                followerCount,
                followingCount,
                isFollowing,
                isOwner,
                storyResponses,
                hasNext,
                nextCursor
        );
    }


    @Transactional
    public IntroductionUpdateResponse updateIntroduction(
            Long loginUserId,
            IntroductionUpdateRequest request
    ) {
        // 1. 로그인 사용자 조회
        User user = userRepository.findById(loginUserId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.USER_NOT_FOUND
                ));

        // 2. 프로필 소개 수정
        user.updateIntroduction(request.introduction());

        // 3. 변경 사항 저장 및 updatedAt 갱신
        userRepository.flush();

        // 4. 응답 반환
        return new IntroductionUpdateResponse(
                user.getId(),
                user.getIntroduction(),
                user.getUpdatedAt()
        );
    }

}
