package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.story.dto.StoryLikeResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryLike;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoryLikeServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long STORY_ID = 25L;

    @Mock private StoryAccessChecker accessChecker;
    @Mock private StoryRepository storyRepository;
    @Mock private StoryLikeRepository storyLikeRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private StoryLikeService service;

    @Test
    void 좋아요를_누르면_저장하고_좋아요_수를_돌려준다() {
        Story story = mock(Story.class);
        User user = mock(User.class);
        when(accessChecker.requireViewable(USER_ID, STORY_ID)).thenReturn(story);
        when(storyLikeRepository.existsByStory_IdAndUser_Id(STORY_ID, USER_ID)).thenReturn(false);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
        when(storyLikeRepository.countByStory_Id(STORY_ID)).thenReturn(24L);

        StoryLikeResponse response = service.like(USER_ID, STORY_ID);

        assertThat(response.storyId()).isEqualTo(STORY_ID);
        assertThat(response.likeCount()).isEqualTo(24);
        assertThat(response.isLiked()).isTrue();
        ArgumentCaptor<StoryLike> saved = ArgumentCaptor.forClass(StoryLike.class);
        verify(storyLikeRepository).save(saved.capture());
        assertThat(saved.getValue().getStory()).isSameAs(story);
        assertThat(saved.getValue().getUser()).isSameAs(user);
    }

    @Test
    void 이미_눌렀으면_다시_저장하지_않고_현재_상태를_돌려준다() {
        when(accessChecker.requireViewable(USER_ID, STORY_ID)).thenReturn(mock(Story.class));
        when(storyLikeRepository.existsByStory_IdAndUser_Id(STORY_ID, USER_ID)).thenReturn(true);
        when(storyLikeRepository.countByStory_Id(STORY_ID)).thenReturn(7L);

        StoryLikeResponse response = service.like(USER_ID, STORY_ID);

        assertThat(response.isLiked()).isTrue();
        assertThat(response.likeCount()).isEqualTo(7);
        verify(storyLikeRepository, never()).save(any());
    }

    @Test
    void 볼_수_없는_스토리에는_좋아요를_누를_수_없다() {
        when(accessChecker.requireViewable(USER_ID, STORY_ID))
                .thenThrow(new CustomException(CustomErrorCode.STORY_NOT_FOUND));

        assertThatThrownBy(() -> service.like(USER_ID, STORY_ID)).isInstanceOf(CustomException.class);
        verify(storyLikeRepository, never()).save(any());
    }

    @Test
    void 좋아요를_취소하면_지우고_현재_좋아요_수를_돌려준다() {
        when(storyRepository.existsById(STORY_ID)).thenReturn(true);
        when(storyLikeRepository.countByStory_Id(STORY_ID)).thenReturn(23L);

        StoryLikeResponse response = service.unlike(USER_ID, STORY_ID);

        verify(storyLikeRepository).deleteByStoryAndUser(STORY_ID, USER_ID);
        assertThat(response.isLiked()).isFalse();
        assertThat(response.likeCount()).isEqualTo(23);
    }

    @Test
    void 없는_스토리의_좋아요_취소는_404이다() {
        when(storyRepository.existsById(STORY_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.unlike(USER_ID, STORY_ID))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));
        verify(storyLikeRepository, never()).deleteByStoryAndUser(any(), any());
    }
}
