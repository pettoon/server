
package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.dto.UserSearchItemResponse;
import com.pettoon.backend.domain.user.dto.UserSearchResponse;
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
import java.util.List;
import java.util.Set;
import java.util.HashSet;

@Service
@RequiredArgsConstructor
public class UserSearchService {

    private final PetRepository petRepository;
    private final FollowRepository followRepository;
    private final StorageService storageService;

    @Transactional(readOnly = true)
    public UserSearchResponse searchUsers(
            Long userId,
            String nickname,
            Long cursor,
            Integer size
    ) {
        // 1. 페이지 크기 검증
        int pageSize = size == null ? 20 : size;

        if (pageSize < 1 || pageSize > 100) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 2. 커서 검증
        if (cursor != null && cursor <= 0) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        // 3. 검색어 정리 (공백이면 전체 조회)
        String keyword = nickname == null || nickname.isBlank()
                ? null
                : nickname.trim();

        // 4. 반려동물 이름 검색
        List<Pet> pets;

        if (keyword == null) {
            pets = petRepository.findAllSearchPets(
                    userId,
                    cursor,
                    PageRequest.of(0, pageSize + 1)
            );
        } else {
            pets = petRepository.searchPetsByName(
                    userId,
                    keyword,
                    cursor,
                    PageRequest.of(0, pageSize + 1)
            );
        }

        // 5. 다음 페이지 여부
        boolean hasNext = pets.size() > pageSize;

        List<Pet> pagePets = hasNext
                ? pets.subList(0, pageSize)
                : pets;

        if (pagePets.isEmpty()) {
            return new UserSearchResponse(List.of(), false, null);
        }

        // 6. 검색된 사용자 ID 추출
        List<Long> targetUserIds = pagePets.stream()
                .map(pet -> pet.getUser().getId())
                .toList();

        // 7. 팔로우 중인 사용자 ID 일괄 조회
        Set<Long> followingIds = new HashSet<>(
                followRepository.findFollowingUserIds(userId, targetUserIds)
        );

        // 8. 검색 결과 DTO 변환
        List<UserSearchItemResponse> users = pagePets.stream()
                .map(pet -> {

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

                    Long targetUserId = pet.getUser().getId();

                    return new UserSearchItemResponse(
                            targetUserId,
                            pet.getUser().getNickname(),
                            pet.getId(),
                            pet.getName(),
                            pet.getGender().name(),
                            age,
                            pet.getBreed(),
                            profileImageUrl,
                            followingIds.contains(targetUserId)
                    );
                })
                .toList();

        // 9. 다음 페이지 커서
        Long nextCursor = hasNext
                ? pagePets.get(pagePets.size() - 1).getUser().getId()
                : null;

        return new UserSearchResponse(users, hasNext, nextCursor);
    }
}
