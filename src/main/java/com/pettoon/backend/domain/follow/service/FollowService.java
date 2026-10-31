
package com.pettoon.backend.domain.follow.service;

import com.pettoon.backend.domain.follow.entity.Follow;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FollowService {

    private final FollowRepository followRepository;
    private final PetRepository petRepository;
    private final UserRepository userRepository;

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

        // 중복 팔로우 방지
        if (followRepository.existsByFollower_IdAndFollowing_Id(
                follower.getId(), following.getId())) {
            throw new CustomException(CustomErrorCode.ALREADY_FOLLOWING);
        }

        Follow follow = Follow.create(follower, following);
        followRepository.save(follow);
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
}
