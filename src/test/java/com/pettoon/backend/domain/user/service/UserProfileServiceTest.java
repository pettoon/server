
package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryVisibility;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.dto.UserProfileResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock UserRepository userRepository;
    @Mock PetRepository petRepository;
    @Mock FollowRepository followRepository;
    @Mock StoryRepository storyRepository;
    @Mock StorageService storageService;
    @Mock
    UserBlockRepository userBlockRepository;

    @InjectMocks UserProfileService userProfileService;

    private User user;
    private Pet pet;

    @BeforeEach
    void setUp() {
        user = mock(User.class);
        pet = mock(Pet.class);
    }

    private void stubProfile(Long targetUserId) {
        when(userRepository.findById(targetUserId))
                .thenReturn(Optional.of(user));

        when(petRepository.findByUserId(targetUserId))
                .thenReturn(Optional.of(pet));
    }

    @Test
    void 본인_프로필은_친구공개_스토리까지_조회한다() {
        Long userId = 1L;
        stubProfile(userId);

        when(pet.getGender()).thenReturn(PetGender.MALE);

        when(storyRepository.countVisibleProfileStories(
                userId, true, StoryVisibility.PUBLIC
        )).thenReturn(0L);

        when(storyRepository.findProfileStoriesFirst(
                eq(userId), eq(true), eq(StoryVisibility.PUBLIC), any(PageRequest.class)
        )).thenReturn(List.of());

        UserProfileResponse response =
                userProfileService.getUserProfile(userId, userId, null, 10);

        assertThat(response.isOwner()).isTrue();

        verify(storyRepository).findProfileStoriesFirst(
                eq(userId), eq(true), eq(StoryVisibility.PUBLIC), any(PageRequest.class)
        );
    }

    @Test
    void 맞팔친구는_친구공개_스토리까지_조회한다() {
        stubProfile(2L);

        when(pet.getGender()).thenReturn(PetGender.MALE);

        when(followRepository.existsByFollower_IdAndFollowing_Id(1L, 2L))
                .thenReturn(true);
        when(followRepository.existsByFollower_IdAndFollowing_Id(2L, 1L))
                .thenReturn(true);

        when(storyRepository.findProfileStoriesFirst(
                eq(2L), eq(true), eq(StoryVisibility.PUBLIC), any(PageRequest.class)
        )).thenReturn(List.of());

        UserProfileResponse response =
                userProfileService.getUserProfile(1L, 2L, null, 10);

        assertThat(response.isFollowing()).isTrue();
        assertThat(response.isOwner()).isFalse();

        verify(storyRepository).findProfileStoriesFirst(
                eq(2L), eq(true), eq(StoryVisibility.PUBLIC), any(PageRequest.class)
        );
    }

    @Test
    void 맞팔이_아니면_PUBLIC_스토리만_조회한다() {
        stubProfile(2L);

        when(pet.getGender()).thenReturn(PetGender.MALE);

        when(storyRepository.findProfileStoriesFirst(
                eq(2L), eq(false), eq(StoryVisibility.PUBLIC), any(PageRequest.class)
        )).thenReturn(List.of());

        UserProfileResponse response =
                userProfileService.getUserProfile(1L, 2L, null, 10);

        assertThat(response.isOwner()).isFalse();
        assertThat(response.isFollowing()).isFalse();

        verify(storyRepository).findProfileStoriesFirst(
                eq(2L), eq(false), eq(StoryVisibility.PUBLIC), any(PageRequest.class)
        );
    }

    @Test
    void 다른_사용자의_스토리를_커서로_사용하면_실패한다() {
        stubProfile(2L);

        Story cursorStory = mock(Story.class);
        User otherUser = mock(User.class);

        when(storyRepository.findById(99L))
                .thenReturn(Optional.of(cursorStory));
        when(cursorStory.getUser()).thenReturn(otherUser);
        when(otherUser.getId()).thenReturn(3L);

        assertThatThrownBy(() ->
                userProfileService.getUserProfile(1L, 2L, 99L, 10)
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 맞팔이_아니면_FRIENDS_스토리를_커서로_사용할_수_없다() {
        stubProfile(2L);

        Story cursorStory = mock(Story.class);
        User author = mock(User.class);

        when(storyRepository.findById(99L))
                .thenReturn(Optional.of(cursorStory));
        when(cursorStory.getUser()).thenReturn(author);
        when(author.getId()).thenReturn(2L);
        when(cursorStory.getVisibility()).thenReturn(StoryVisibility.FRIENDS);

        assertThatThrownBy(() ->
                userProfileService.getUserProfile(1L, 2L, 99L, 10)
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 잘못된_페이지_크기는_거부한다() {
        assertThatThrownBy(() ->
                userProfileService.getUserProfile(1L, 2L, null, 101)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(userRepository, storyRepository);
    }

    @Test
    void 잘못된_커서는_거부한다() {
        assertThatThrownBy(() ->
                userProfileService.getUserProfile(1L, 2L, -1L, 10)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(userRepository, storyRepository);
    }

    @Test
    void 존재하지_않는_사용자는_조회할_수_없다() {
        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                userProfileService.getUserProfile(1L, 99L, null, 10)
        ).isInstanceOf(CustomException.class);
    }
}
