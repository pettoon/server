
package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.story.dto.StoryCreateRequest;
import com.pettoon.backend.domain.story.dto.StoryCreateResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryVisibility;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoryServiceTest {

    @Mock
    private StoryRepository storyRepository;

    @Mock
    private WebtoonRepository webtoonRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private StoryService storyService;

    private User user;
    private Webtoon webtoon;

    private final Long userId = 1L;
    private final Long webtoonId = 17L;

    @BeforeEach
    void setUp() {
        user = mock(User.class);
        webtoon = mock(Webtoon.class);
    }

    @Test
    void 스토리_등록에_성공한다() {
        // given
        StoryCreateRequest request = new StoryCreateRequest(
                webtoonId,
                "오늘 콩이랑 산책했어요!",
                StoryVisibility.PUBLIC
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(webtoonRepository.findByIdAndUser_Id(webtoonId, userId))
                .thenReturn(Optional.of(webtoon));

        when(webtoon.getId()).thenReturn(webtoonId);
        when(webtoon.getImageUrl()).thenReturn("test/webtoon.png");

        when(storageService.presignGet("test/webtoon.png"))
                .thenReturn("https://example.com/webtoon.png");

        Story savedStory = mock(Story.class);

        when(savedStory.getId()).thenReturn(12L);
        when(savedStory.getVisibility())
                .thenReturn(StoryVisibility.PUBLIC);
        when(savedStory.getCreatedAt())
                .thenReturn(LocalDateTime.of(2026, 10, 29, 22, 0));

        when(storyRepository.save(any(Story.class)))
                .thenReturn(savedStory);

        // when
        StoryCreateResponse response =
                storyService.createStory(userId, request);

        // then
        assertThat(response.storyId()).isEqualTo(12L);
        assertThat(response.webtoonId()).isEqualTo(17L);
        assertThat(response.imageUrl())
                .isEqualTo("https://example.com/webtoon.png");
        assertThat(response.visibility()).isEqualTo("PUBLIC");
        assertThat(response.createdAt()).isNotNull();

        ArgumentCaptor<Story> captor =
                ArgumentCaptor.forClass(Story.class);

        verify(storyRepository).save(captor.capture());

        Story story = captor.getValue();

        assertThat(story.getUser()).isSameAs(user);
        assertThat(story.getWebtoon()).isSameAs(webtoon);
        assertThat(story.getContent())
                .isEqualTo("오늘 콩이랑 산책했어요!");
        assertThat(story.getVisibility())
                .isEqualTo(StoryVisibility.PUBLIC);

        verify(storageService).presignGet("test/webtoon.png");
    }

    @Test
    void 존재하지_않는_웹툰이면_등록에_실패한다() {
        // given
        StoryCreateRequest request = new StoryCreateRequest(
                999L,
                "테스트",
                StoryVisibility.PUBLIC
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(webtoonRepository.findByIdAndUser_Id(999L, userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.createStory(userId, request)
        ).isInstanceOf(CustomException.class);

        verify(storyRepository, never()).save(any(Story.class));
        verifyNoInteractions(storageService);
    }

    @Test
    void 다른_사용자의_웹툰이면_등록에_실패한다() {
        // given
        StoryCreateRequest request = new StoryCreateRequest(
                webtoonId,
                "다른 사람의 웹툰",
                StoryVisibility.PUBLIC
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // 사용자 ID와 웹툰 소유자가 일치하지 않아 조회 실패
        when(webtoonRepository.findByIdAndUser_Id(webtoonId, userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.createStory(userId, request)
        ).isInstanceOf(CustomException.class);

        verify(storyRepository, never()).save(any(Story.class));
        verifyNoInteractions(storageService);
    }

    @Test
    void 존재하지_않는_사용자면_등록에_실패한다() {
        // given
        StoryCreateRequest request = new StoryCreateRequest(
                webtoonId,
                "테스트",
                StoryVisibility.FRIENDS
        );

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.createStory(userId, request)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(webtoonRepository);
        verifyNoInteractions(storyRepository);
        verifyNoInteractions(storageService);
    }
}
