
package com.pettoon.backend.domain.block.service;

import com.pettoon.backend.domain.block.dto.BlockedUserResponse;
import com.pettoon.backend.domain.block.entity.UserBlock;
import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.ThumbnailKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserBlockService {

    private final UserBlockRepository userBlockRepository;
    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final StorageService storageService;
    private final FollowRepository followRepository;

    @Transactional
    public void blockUser(Long loginUserId, Long targetUserId) {

        // 1. 자기 자신 차단 방지
        if (loginUserId.equals(targetUserId)) {
            throw new CustomException(
                    CustomErrorCode.CANNOT_BLOCK_SELF
            );
        }

        // 2. 이미 차단한 사용자 확인
        if (userBlockRepository.existsByBlocker_IdAndBlocked_Id(
                loginUserId, targetUserId
        )) {
            throw new CustomException(
                    CustomErrorCode.ALREADY_BLOCKED
            );
        }

        // 3. 차단하는 사용자 조회
        User blocker = userRepository.findById(loginUserId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.USER_NOT_FOUND
                ));

        // 4. 차단 대상 사용자 조회
        User blocked = userRepository.findById(targetUserId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.USER_NOT_FOUND
                ));


        // 5. 차단 관계 저장
        userBlockRepository.save(
                UserBlock.create(blocker, blocked)
        );

        // 6. 양방향 팔로우 관계 해제
        followRepository.deleteBothDirections(
                loginUserId,
                targetUserId
        );

    }

    @Transactional
    public void unblockUser(Long loginUserId, Long targetUserId) {

        userBlockRepository
                .findByBlocker_IdAndBlocked_Id(loginUserId, targetUserId)
                .ifPresent(userBlockRepository::delete);
    }


    @Transactional(readOnly = true)
    public List<BlockedUserResponse> getBlockedUsers(Long loginUserId) {

        // 1. 내가 차단한 사용자 목록 조회
        List<UserBlock> blocks =
                userBlockRepository.findByBlocker_IdOrderByCreatedAtDesc(loginUserId);

        if (blocks.isEmpty()) {
            return List.of();
        }

        // 2. 차단한 사용자 ID 추출
        List<Long> blockedUserIds = blocks.stream()
                .map(block -> block.getBlocked().getId())
                .toList();

        // 3. 반려동물 정보 일괄 조회
        Map<Long, Pet> petMap = petRepository.findByUserIdIn(blockedUserIds)
                .stream()
                .collect(Collectors.toMap(
                        pet -> pet.getUser().getId(),
                        Function.identity()
                ));

        // 4. 응답 DTO 변환
        return blocks.stream()
                .map(block -> {

                    Long blockedUserId = block.getBlocked().getId();
                    Pet pet = petMap.get(blockedUserId);

                    if (pet == null) {
                        return new BlockedUserResponse(
                                blockedUserId,
                                null,
                                null,
                                null,
                                null,
                                null
                        );
                    }

                    String profileImageUrl = pet.getProfileImageKey() == null
                            ? null
                            : storageService.presignGet(
                                    ThumbnailKeys.display(pet.getProfileImageKey(), pet.getProfileThumbnailKey()));

                    Integer age = pet.getBirthDate() == null
                            ? null
                            : Period.between(
                            pet.getBirthDate(),
                            LocalDate.now()
                    ).getYears();

                    return new BlockedUserResponse(
                            blockedUserId,
                            pet.getName(),
                            profileImageUrl,
                            pet.getBreed(),
                            age,
                            pet.getGender()
                    );
                })
                .toList();
    }

}
