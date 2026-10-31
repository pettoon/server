
package com.pettoon.backend.domain.follow.service;

import com.pettoon.backend.domain.follow.entity.Follow;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    @Mock
    private FollowRepository followRepository;

    @Mock
    private PetRepository petRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FollowService followService;

    private User loginUser;
    private User targetUser;
    private Pet targetPet;

    private final Long userId = 1L;
    private final Long targetUserId = 2L;
    private final Long petId = 10L;

    @BeforeEach
    void setUp() {
        loginUser = mock(User.class);
        targetUser = mock(User.class);
        targetPet = mock(Pet.class);
    }

    @Test
    @DisplayName("팔로우 성공")
    void follow_success() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(loginUser.getId()).thenReturn(userId);
        when(targetUser.getId()).thenReturn(targetUserId);

        when(followRepository.existsByFollower_IdAndFollowing_Id(
                userId, targetUserId))
                .thenReturn(false);

        // when
        followService.follow(userId, petId);

        // then
        verify(followRepository).save(any(Follow.class));
    }

    @Test
    @DisplayName("이미 팔로우한 사용자는 다시 팔로우할 수 없다")
    void follow_alreadyFollowing() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(loginUser.getId()).thenReturn(userId);
        when(targetUser.getId()).thenReturn(targetUserId);

        when(followRepository.existsByFollower_IdAndFollowing_Id(
                userId, targetUserId))
                .thenReturn(true);

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.follow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verify(followRepository, never()).save(any(Follow.class));
    }

    @Test
    @DisplayName("자기 자신은 팔로우할 수 없다")
    void follow_self() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(loginUser.getId()).thenReturn(userId);
        when(targetUser.getId()).thenReturn(userId);

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.follow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verify(followRepository, never()).save(any(Follow.class));
    }

    @Test
    @DisplayName("존재하지 않는 반려동물은 팔로우할 수 없다")
    void follow_petNotFound() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.empty());

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.follow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verify(followRepository, never()).save(any(Follow.class));
    }

    @Test
    @DisplayName("존재하지 않는 사용자는 팔로우할 수 없다")
    void follow_userNotFound() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.follow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verifyNoInteractions(petRepository, followRepository);
    }

    @Test
    @DisplayName("언팔로우 성공")
    void unfollow_success() {
        // given
        Follow follow = mock(Follow.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(loginUser.getId()).thenReturn(userId);
        when(targetUser.getId()).thenReturn(targetUserId);

        when(followRepository.findByFollower_IdAndFollowing_Id(
                userId, targetUserId))
                .thenReturn(Optional.of(follow));

        // when
        followService.unfollow(userId, petId);

        // then
        verify(followRepository).delete(follow);
    }

    @Test
    @DisplayName("팔로우 관계가 없으면 언팔로우할 수 없다")
    void unfollow_notFound() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(loginUser.getId()).thenReturn(userId);
        when(targetUser.getId()).thenReturn(targetUserId);

        when(followRepository.findByFollower_IdAndFollowing_Id(
                userId, targetUserId))
                .thenReturn(Optional.empty());

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.unfollow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verify(followRepository, never()).delete(any(Follow.class));
    }

    @Test
    @DisplayName("자기 자신은 언팔로우할 수 없다")
    void unfollow_self() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(loginUser.getId()).thenReturn(userId);
        when(targetUser.getId()).thenReturn(userId);

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.unfollow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verify(followRepository, never()).delete(any(Follow.class));
    }

    @Test
    @DisplayName("존재하지 않는 반려동물은 언팔로우할 수 없다")
    void unfollow_petNotFound() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(loginUser));
        when(petRepository.findById(petId))
                .thenReturn(Optional.empty());

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.unfollow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verify(followRepository, never()).delete(any(Follow.class));
    }

    @Test
    @DisplayName("존재하지 않는 사용자는 언팔로우할 수 없다")
    void unfollow_userNotFound() {
        // given
        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // when
        CustomException exception = catchThrowableOfType(
                () -> followService.unfollow(userId, petId),
                CustomException.class
        );

        // then
        assertThat(exception).isNotNull();
        verifyNoInteractions(petRepository, followRepository);
    }
}
