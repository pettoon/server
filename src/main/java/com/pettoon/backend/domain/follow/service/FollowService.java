
package com.pettoon.backend.domain.follow.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.follow.dto.FollowUserResponse;
import com.pettoon.backend.domain.follow.dto.FollowerListResponse;
import com.pettoon.backend.domain.follow.dto.FollowingListResponse;
import com.pettoon.backend.domain.follow.entity.Follow;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.service.NotificationService;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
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
import java.time.Period;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FollowService {

    private final FollowRepository followRepository;
    private final PetRepository petRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final UserBlockRepository userBlockRepository;
    private final NotificationService notificationService;

    // 팔로우
    @Transactional
    public void follow(Long userId, Long petId) {

        User follower = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.USER_NOT_FOUND));

        Pet pet = petRepository.findById(petId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.PET_NOT_FOUND));

        User following = pet.getUser();

        // 자기 자신 팔로우 방지
        if (follower.getId().equals(following.getId())) {
            throw new CustomException(CustomErrorCode.CANNOT_FOLLOW_SELF);
        }


        // 차단 관계 사용자 간 팔로우 방지 (양방향 확인)
        if (userBlockRepository
                .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                        follower.getId(),
                        following.getId(),
                        following.getId(),
                        follower.getId()
                )) {
            throw new CustomException(
                    CustomErrorCode.CANNOT_FOLLOW_BLOCKED_USER
            );
        }


        // 중복 팔로우 방지
        if (followRepository.existsByFollower_IdAndFollowing_Id(
                follower.getId(), following.getId())) {
            throw new CustomException(CustomErrorCode.ALREADY_FOLLOWING);
        }

        Follow follow = Follow.create(follower, following);
        followRepository.save(follow);

        // 팔로우 알림 생성
        notificationService.createNotification(
                following,
                follower,
                null,
                NotificationType.FOLLOW,
                null
        );
    }

    // 언팔로우
    @Transactional
    public void unfollow(Long userId, Long petId) {

        User follower = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.USER_NOT_FOUND));

        Pet pet = petRepository.findById(petId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.PET_NOT_FOUND));

        User following = pet.getUser();

        // 자기 자신 언팔로우 방지
        if (follower.getId().equals(following.getId())) {
            throw new CustomException(CustomErrorCode.CANNOT_FOLLOW_SELF);
        }

        Follow follow = followRepository
                .findByFollower_IdAndFollowing_Id(follower.getId(), following.getId())
                .orElseThrow(() -> new CustomException(CustomErrorCode.FOLLOW_NOT_FOUND));

        followRepository.delete(follow);
    }


    // 팔로워 목록 조회
    @Transactional(readOnly = true)
    public FollowerListResponse getFollowers(
            Long userId,
            Long cursor,
            Integer size
    ) {
        int pageSize = validatePagination(cursor, size);

        validateUser(userId);

        List<Follow> follows = followRepository.findFollowers(
                userId,
                cursor,
                PageRequest.of(0, pageSize + 1)
        );

        boolean hasNext = follows.size() > pageSize;

        List<Follow> pageFollows = hasNext
                ? follows.subList(0, pageSize)
                : follows;

        List<Long> targetUserIds = pageFollows.stream()
                .map(follow -> follow.getFollower().getId())
                .toList();

        List<FollowUserResponse> followers =
                toFollowUserResponses(userId, targetUserIds, false);

        Long nextCursor = hasNext
                ? pageFollows.get(pageFollows.size() - 1).getId()
                : null;

        return new FollowerListResponse(
                followRepository.countByFollowing_Id(userId),
                followRepository.countByFollower_Id(userId),
                followers,
                hasNext,
                nextCursor
        );
    }

    // 팔로잉 목록 조회
    @Transactional(readOnly = true)
    public FollowingListResponse getFollowing(
            Long userId,
            Long cursor,
            Integer size
    ) {
        int pageSize = validatePagination(cursor, size);

        validateUser(userId);

        List<Follow> follows = followRepository.findFollowing(
                userId,
                cursor,
                PageRequest.of(0, pageSize + 1)
        );

        boolean hasNext = follows.size() > pageSize;

        List<Follow> pageFollows = hasNext
                ? follows.subList(0, pageSize)
                : follows;

        List<Long> targetUserIds = pageFollows.stream()
                .map(follow -> follow.getFollowing().getId())
                .toList();

        List<FollowUserResponse> following =
                toFollowUserResponses(userId, targetUserIds, true);

        Long nextCursor = hasNext
                ? pageFollows.get(pageFollows.size() - 1).getId()
                : null;

        return new FollowingListResponse(
                followRepository.countByFollowing_Id(userId),
                followRepository.countByFollower_Id(userId),
                following,
                hasNext,
                nextCursor
        );
    }

    // 페이지네이션 검증
    private int validatePagination(Long cursor, Integer size) {
        int pageSize = size == null ? 20 : size;

        if (pageSize < 1 || pageSize > 100) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        if (cursor != null && cursor <= 0) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        return pageSize;
    }

    // 사용자 존재 여부 검증
    private void validateUser(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new CustomException(CustomErrorCode.USER_NOT_FOUND);
        }
    }

    // 팔로워 / 팔로잉 공통 응답 변환
    private List<FollowUserResponse> toFollowUserResponses(
            Long userId,
            List<Long> targetUserIds,
            boolean followingList
    ) {
        if (targetUserIds.isEmpty()) {
            return List.of();
        }

        // 반려동물 일괄 조회
        Map<Long, Pet> petMap = petRepository
                .findByUserIdIn(targetUserIds)
                .stream()
                .collect(Collectors.toMap(
                        pet -> pet.getUser().getId(),
                        Function.identity()
                ));

        // 팔로워 목록에서는 실제 팔로우 여부를 일괄 조회
        Set<Long> followingIds = followingList
                ? Set.copyOf(targetUserIds)
                : new HashSet<>(
                followRepository.findFollowingUserIds(
                        userId,
                        targetUserIds
                )
        );

        return targetUserIds.stream()
                .filter(petMap::containsKey)
                .map(targetUserId -> {
                    Pet pet = petMap.get(targetUserId);

                    String profileImageUrl =
                            pet.getProfileImageKey() == null
                                    ? null
                                    : storageService.presignGet(
                                            ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

                    Integer age = pet.getBirthDate() == null
                            ? null
                            : Period.between(
                            pet.getBirthDate(),
                            LocalDate.now()
                    ).getYears();

                    return new FollowUserResponse(
                            targetUserId,
                            pet.getId(),
                            pet.getName(),
                            profileImageUrl,
                            pet.getGender().name(),
                            age,
                            pet.getBreed(),
                            followingIds.contains(targetUserId)
                    );
                })
                .toList();
    }

}
