
package com.pettoon.backend.domain.follow.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.follow.dto.FollowerListResponse;
import com.pettoon.backend.domain.follow.dto.FollowingListResponse;
import com.pettoon.backend.domain.follow.entity.Follow;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.service.NotificationService;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    @Mock
    private NotificationService notificationService;

    @Mock
    private UserBlockRepository userBlockRepository;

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

    // ==================== 팔로우 테스트 ====================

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

        verify(notificationService).createNotification(
                targetUser,
                loginUser,
                null,
                NotificationType.FOLLOW,
                null
        );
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
        verifyNoInteractions(notificationService);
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
        verifyNoInteractions(notificationService);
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

    // ==================== 언팔로우 테스트 ====================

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

    // ==================== 팔로워 목록 조회 테스트 ====================

    @Test
    @DisplayName("팔로워가 없으면 빈 목록을 반환한다")
    void getFollowers_empty() {
        // given
        when(userRepository.existsById(userId)).thenReturn(true);

        when(followRepository.findFollowers(
                eq(userId), eq(null), any(PageRequest.class)
        )).thenReturn(List.of());

        when(followRepository.countByFollower_Id(userId))
                .thenReturn(2L);

        // when
        FollowerListResponse response =
                followService.getFollowers(userId, null, 20);

        // then
        assertThat(response.followerCount()).isZero();
        assertThat(response.followingCount()).isEqualTo(2L);
        assertThat(response.followers()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verify(petRepository, never()).findByUserIdIn(any());
    }

    @Test
    @DisplayName("팔로워 목록을 정상 조회하고 팔로우 여부를 반환한다")
    void getFollowers_success() {
        // given
        Follow follow = mock(Follow.class);

        when(userRepository.existsById(userId)).thenReturn(true);

        when(followRepository.findFollowers(
                eq(userId), eq(null), any(PageRequest.class)
        )).thenReturn(List.of(follow));

        when(follow.getFollower()).thenReturn(targetUser);
        when(targetUser.getId()).thenReturn(targetUserId);

        when(petRepository.findByUserIdIn(any(Collection.class)))
                .thenReturn(List.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(targetPet.getId()).thenReturn(petId);
        when(targetPet.getName()).thenReturn("초코");
        when(targetPet.getBreed()).thenReturn("말티즈");
        when(targetPet.getGender()).thenReturn(PetGender.MALE);

        when(followRepository.findFollowingUserIds(
                eq(userId), eq(List.of(targetUserId))
        )).thenReturn(List.of(targetUserId));

        when(followRepository.countByFollowing_Id(userId))
                .thenReturn(1L);

        // when
        FollowerListResponse response =
                followService.getFollowers(userId, null, 20);

        // then
        assertThat(response.followerCount()).isEqualTo(1L);
        assertThat(response.followers()).hasSize(1);
        assertThat(response.followers().get(0).userId())
                .isEqualTo(targetUserId);
        assertThat(response.followers().get(0).petId())
                .isEqualTo(petId);
        assertThat(response.followers().get(0).petName())
                .isEqualTo("초코");
        assertThat(response.followers().get(0).breed())
                .isEqualTo("말티즈");
        assertThat(response.followers().get(0).gender())
                .isEqualTo(PetGender.MALE.name());
        assertThat(response.followers().get(0).isFollowing())
                .isTrue();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
    }

    @Test
    @DisplayName("팔로워를 맞팔로우하지 않으면 isFollowing은 false다")
    void getFollowers_notFollowingBack() {
        // given
        Follow follow = mock(Follow.class);

        when(userRepository.existsById(userId)).thenReturn(true);

        when(followRepository.findFollowers(
                eq(userId), eq(null), any(PageRequest.class)
        )).thenReturn(List.of(follow));

        when(follow.getFollower()).thenReturn(targetUser);
        when(targetUser.getId()).thenReturn(targetUserId);

        when(petRepository.findByUserIdIn(any(Collection.class)))
                .thenReturn(List.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(targetPet.getGender()).thenReturn(PetGender.MALE);

        // when
        FollowerListResponse response =
                followService.getFollowers(userId, null, 20);

        // then
        assertThat(response.followers()).hasSize(1);
        assertThat(response.followers().get(0).isFollowing())
                .isFalse();
    }

    // ==================== 팔로잉 목록 조회 테스트 ====================

    @Test
    @DisplayName("팔로잉이 없으면 빈 목록을 반환한다")
    void getFollowing_empty() {
        // given
        when(userRepository.existsById(userId)).thenReturn(true);

        when(followRepository.findFollowing(
                eq(userId), eq(null), any(PageRequest.class)
        )).thenReturn(List.of());

        when(followRepository.countByFollowing_Id(userId))
                .thenReturn(3L);

        // when
        FollowingListResponse response =
                followService.getFollowing(userId, null, 20);

        // then
        assertThat(response.followerCount()).isEqualTo(3L);
        assertThat(response.followingCount()).isZero();
        assertThat(response.following()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verify(petRepository, never()).findByUserIdIn(any());
    }

    @Test
    @DisplayName("팔로잉 목록을 정상 조회하고 isFollowing은 true다")
    void getFollowing_success() {
        // given
        Follow follow = mock(Follow.class);

        when(userRepository.existsById(userId)).thenReturn(true);

        when(followRepository.findFollowing(
                eq(userId), eq(null), any(PageRequest.class)
        )).thenReturn(List.of(follow));

        when(follow.getFollowing()).thenReturn(targetUser);
        when(targetUser.getId()).thenReturn(targetUserId);

        when(petRepository.findByUserIdIn(any(Collection.class)))
                .thenReturn(List.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(targetPet.getId()).thenReturn(petId);
        when(targetPet.getName()).thenReturn("초코");
        when(targetPet.getGender()).thenReturn(PetGender.MALE);

        when(followRepository.countByFollower_Id(userId))
                .thenReturn(1L);

        // when
        FollowingListResponse response =
                followService.getFollowing(userId, null, 20);

        // then
        assertThat(response.followingCount()).isEqualTo(1L);
        assertThat(response.following()).hasSize(1);
        assertThat(response.following().get(0).userId())
                .isEqualTo(targetUserId);
        assertThat(response.following().get(0).petId())
                .isEqualTo(petId);
        assertThat(response.following().get(0).petName())
                .isEqualTo("초코");
        assertThat(response.following().get(0).gender())
                .isEqualTo(PetGender.MALE.name());
        assertThat(response.following().get(0).isFollowing())
                .isTrue();

        verify(followRepository, never())
                .findFollowingUserIds(any(), any());
    }

    @Test
    @DisplayName("팔로잉 목록에서 다음 페이지가 있으면 Follow ID를 커서로 반환한다")
    void getFollowing_pagination() {
        // given
        Follow firstFollow = mock(Follow.class);
        Follow secondFollow = mock(Follow.class);

        when(userRepository.existsById(userId)).thenReturn(true);

        when(followRepository.findFollowing(
                eq(userId), eq(null), any(PageRequest.class)
        )).thenReturn(List.of(firstFollow, secondFollow));

        when(firstFollow.getFollowing()).thenReturn(targetUser);
        when(targetUser.getId()).thenReturn(targetUserId);
        when(firstFollow.getId()).thenReturn(10L);

        when(petRepository.findByUserIdIn(any(Collection.class)))
                .thenReturn(List.of(targetPet));

        when(targetPet.getUser()).thenReturn(targetUser);
        when(targetPet.getGender()).thenReturn(PetGender.MALE);

        // when
        FollowingListResponse response =
                followService.getFollowing(userId, null, 1);

        // then
        assertThat(response.following()).hasSize(1);
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(10L);

        verify(followRepository).findFollowing(
                eq(userId),
                eq(null),
                eq(PageRequest.of(0, 2))
        );
    }

    // ==================== 예외 처리 테스트 ====================

    @Test
    @DisplayName("size가 허용 범위를 벗어나면 예외가 발생한다")
    void getFollowers_invalidSize() {
        // when & then
        assertThatThrownBy(() ->
                followService.getFollowers(userId, null, 0)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                followService.getFollowing(userId, null, 101)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(
                userRepository,
                petRepository,
                followRepository
        );
    }

    @Test
    @DisplayName("cursor가 0 이하이면 예외가 발생한다")
    void getFollowing_invalidCursor() {
        // when & then
        assertThatThrownBy(() ->
                followService.getFollowing(userId, 0L, 20)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                followService.getFollowers(userId, -1L, 20)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(
                userRepository,
                petRepository,
                followRepository
        );
    }

    @Test
    @DisplayName("존재하지 않는 사용자의 목록을 조회하면 예외가 발생한다")
    void getFollowers_userNotFound() {
        // when & then
        assertThatThrownBy(() ->
                followService.getFollowers(userId, null, 20)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                followService.getFollowing(userId, null, 20)
        ).isInstanceOf(CustomException.class);

        verify(userRepository, times(2)).existsById(userId);
        verifyNoInteractions(petRepository, followRepository);
    }
}
