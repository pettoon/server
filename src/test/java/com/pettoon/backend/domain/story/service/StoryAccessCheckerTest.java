package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoryAccessCheckerTest {

    private static final Long AUTHOR_ID = 10L;
    private static final Long VIEWER_ID = 20L;

    @Mock private StoryRepository storyRepository;
    @Mock private FollowRepository followRepository;

    @InjectMocks
    private StoryAccessChecker checker;

    private Story story(String visibility) {
        User author = mock(User.class);
        when(author.getId()).thenReturn(AUTHOR_ID);
        Story story = Story.create(author, mock(Webtoon.class), List.of(), "글", visibility);
        ReflectionTestUtils.setField(story, "id", 5L);
        when(storyRepository.findById(5L)).thenReturn(Optional.of(story));
        return story;
    }

    private static void assertNotFound(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CustomException.class, e ->
                assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));
    }

    @Test
    void 전체_공개는_누구나_본다() {
        Story story = story(Story.PUBLIC);

        assertThat(checker.requireViewable(VIEWER_ID, 5L)).isSameAs(story);
        verifyNoInteractions(followRepository);
    }

    @Test
    void 내_스토리는_친구_공개여도_내가_본다() {
        story(Story.FRIENDS);

        assertThat(checker.requireViewable(AUTHOR_ID, 5L)).isNotNull();
        verifyNoInteractions(followRepository);
    }

    @Test
    void 친구_공개는_작성자를_팔로우하는_사람만_본다() {
        story(Story.FRIENDS);
        when(followRepository.existsByFollower_IdAndFollowing_Id(VIEWER_ID, AUTHOR_ID)).thenReturn(true);

        assertThat(checker.requireViewable(VIEWER_ID, 5L)).isNotNull();
    }

    @Test
    void 팔로우하지_않는_사람에게_친구_공개는_없는_스토리와_같은_404이다() {
        story(Story.FRIENDS);
        when(followRepository.existsByFollower_IdAndFollowing_Id(VIEWER_ID, AUTHOR_ID)).thenReturn(false);

        assertNotFound(() -> checker.requireViewable(VIEWER_ID, 5L));
    }

    @Test
    void 없는_스토리는_404이다() {
        when(storyRepository.findById(99L)).thenReturn(Optional.empty());

        assertNotFound(() -> checker.requireViewable(VIEWER_ID, 99L));
    }
}
