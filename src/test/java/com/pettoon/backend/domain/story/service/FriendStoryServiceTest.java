
package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.story.dto.StoryListItemResponse;
import com.pettoon.backend.domain.story.dto.StoryListResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryVisibility;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FriendStoryServiceTest {

    @Mock
    private StoryRepository storyRepository;

    @Mock
    private WebtoonRepository webtoonRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private StoryLikeRepository storyLikeRepository;

    @Mock
    private StoryCommentRepository storyCommentRepository;

    @Mock
    private PetRepository petRepository;

    @InjectMocks
    private StoryService storyService;

    private final Long userId = 1L;

    @Test
    void 친구_스토리_첫_페이지를_조회한다() {
        // given
        Story story = createFriendStory(15L, 2L);

        when(storyRepository.findFriendStoriesFirst(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                eq(PageRequest.of(0, 21))
        )).thenReturn(List.of(story));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        when(storyLikeRepository.countByStory_Id(15L))
                .thenReturn(3L);

        when(storyCommentRepository.countByStory_Id(15L))
                .thenReturn(2L);

        when(storyLikeRepository.existsByStory_IdAndUser_Id(15L, userId))
                .thenReturn(true);

        // when
        StoryListResponse response =
                storyService.getFriendStories(userId, null, 20);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        StoryListItemResponse item = response.stories().get(0);

        assertThat(item.storyId()).isEqualTo(15L);
        assertThat(item.userId()).isEqualTo(2L);
        assertThat(item.petId()).isEqualTo(7L);
        assertThat(item.petName()).isEqualTo("두부");
        assertThat(item.imageUrl())
                .isEqualTo("https://example.com/webtoon.png");
        assertThat(item.content()).isEqualTo("오늘도 즐거운 산책!");
        assertThat(item.likeCount()).isEqualTo(3);
        assertThat(item.commentCount()).isEqualTo(2);
        assertThat(item.isLiked()).isTrue();
        assertThat(item.createdAt()).isNotNull();
    }

    @Test
    void 친구_스토리가_없으면_빈_목록을_반환한다() {
        // given
        when(storyRepository.findFriendStoriesFirst(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                eq(PageRequest.of(0, 21))
        )).thenReturn(List.of());

        // when
        StoryListResponse response =
                storyService.getFriendStories(userId, null, 20);

        // then
        assertThat(response.stories()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verifyNoInteractions(storageService);
        verifyNoInteractions(storyLikeRepository);
        verifyNoInteractions(storyCommentRepository);
    }

    @Test
    void 친구_공개_스토리만_조회하도록_요청한다() {
        // given
        when(storyRepository.findFriendStoriesFirst(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                any(PageRequest.class)
        )).thenReturn(List.of());

        // when
        storyService.getFriendStories(userId, null, 20);

        // then
        verify(storyRepository).findFriendStoriesFirst(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                eq(PageRequest.of(0, 21))
        );
    }

    @Test
    void 다음_페이지가_있으면_nextCursor를_반환한다() {
        // given
        Story firstStory = createFriendStory(15L, 2L);

        // size + 1 조회에서 추가로 반환되는 스토리
        Story extraStory = mock(Story.class);

        when(storyRepository.findFriendStoriesFirst(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                eq(PageRequest.of(0, 2))
        )).thenReturn(List.of(firstStory, extraStory));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListResponse response =
                storyService.getFriendStories(userId, null, 1);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.stories().get(0).storyId()).isEqualTo(15L);
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(15L);

        verify(storyRepository).findFriendStoriesFirst(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                eq(PageRequest.of(0, 2))
        );
    }

    @Test
    void 커서를_사용하여_다음_페이지를_조회한다() {
        // given
        Long cursor = 15L;
        LocalDateTime cursorCreatedAt =
                LocalDateTime.of(2026, 10, 30, 15, 0);

        Story cursorStory = mock(Story.class);
        Story nextStory = createFriendStory(14L, 2L);

        when(storyRepository.findById(cursor))
                .thenReturn(Optional.of(cursorStory));

        when(storyRepository.existsAccessibleFriendStory(
                userId, cursor, StoryVisibility.FRIENDS
        )).thenReturn(true);

        when(cursorStory.getCreatedAt())
                .thenReturn(cursorCreatedAt);

        when(storyRepository.findFriendStoriesNext(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                eq(cursorCreatedAt),
                eq(cursor),
                eq(PageRequest.of(0, 2))
        )).thenReturn(List.of(nextStory));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListResponse response =
                storyService.getFriendStories(userId, cursor, 1);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.stories().get(0).storyId()).isEqualTo(14L);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verify(storyRepository).existsAccessibleFriendStory(
                userId, cursor, StoryVisibility.FRIENDS
        );
    }

    @Test
    void 접근할_수_없는_친구_스토리는_커서로_사용할_수_없다() {
        // given
        Long cursor = 15L;
        Story cursorStory = mock(Story.class);

        when(storyRepository.findById(cursor))
                .thenReturn(Optional.of(cursorStory));

        when(storyRepository.existsAccessibleFriendStory(
                userId, cursor, StoryVisibility.FRIENDS
        )).thenReturn(false);

        // when & then
        assertThatThrownBy(() ->
                storyService.getFriendStories(userId, cursor, 20)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));

        verify(storyRepository, never()).findFriendStoriesNext(
                any(), any(), any(), any(), any()
        );
    }

    @Test
    void 존재하지_않는_커서는_사용할_수_없다() {
        // given
        when(storyRepository.findById(999L))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.getFriendStories(userId, 999L, 20)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));

        verify(storyRepository, never()).existsAccessibleFriendStory(
                any(), any(), any()
        );
    }

    @Test
    void 조회_개수가_0이면_예외가_발생한다() {
        assertThatThrownBy(() ->
                storyService.getFriendStories(userId, null, 0)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.INVALID_INPUT));

        verifyNoInteractions(storyRepository);
    }

    @Test
    void 조회_개수가_100을_초과하면_예외가_발생한다() {
        assertThatThrownBy(() ->
                storyService.getFriendStories(userId, null, 101)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.INVALID_INPUT));

        verifyNoInteractions(storyRepository);
    }

    @Test
    void 커서가_0_이하이면_예외가_발생한다() {
        assertThatThrownBy(() ->
                storyService.getFriendStories(userId, 0L, 20)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.getFriendStories(userId, -1L, 20)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storyRepository);
    }

    // ==========================================
    // 테스트용 Mock 데이터
    // ==========================================

    private Story createFriendStory(Long storyId, Long authorId) {
        Story story = mock(Story.class);
        User author = mock(User.class);
        Webtoon webtoon = mock(Webtoon.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        Pet pet = mock(Pet.class);

        when(story.getId()).thenReturn(storyId);
        when(story.getUser()).thenReturn(author);
        when(author.getId()).thenReturn(authorId);

        when(story.getWebtoon()).thenReturn(webtoon);
        when(story.getContent()).thenReturn("오늘도 즐거운 산책!");
        when(story.getCreatedAt()).thenReturn(
                LocalDateTime.of(2026, 10, 30, 15, 0)
        );

        when(webtoon.getImageUrl()).thenReturn("webtoon-key");
        when(webtoon.getGeneration()).thenReturn(generation);
        when(generation.getPet()).thenReturn(pet);

        when(pet.getId()).thenReturn(7L);
        when(pet.getName()).thenReturn("두부");

        // 프로필 이미지가 없으므로 null 반환
        return story;
    }
}
