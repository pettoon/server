
package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.story.dto.*;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryLike;
import com.pettoon.backend.domain.story.entity.StoryVisibility;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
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

    @Mock
    private StoryLikeRepository storyLikeRepository;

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


    @Test
    void 스토리_수정에_성공한다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                "오늘 초코랑 공원에서 놀았어요!",
                StoryVisibility.FRIENDS
        );

        Story story = createMockStory(storyId);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getContent())
                .thenReturn("오늘 초코랑 공원에서 놀았어요!");

        when(story.getVisibility())
                .thenReturn(StoryVisibility.FRIENDS);

        when(storageService.presignGet("test/webtoon.png"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryUpdateResponse response =
                storyService.updateStory(userId, storyId, request);

        // then
        verify(story).update(
                "오늘 초코랑 공원에서 놀았어요!",
                StoryVisibility.FRIENDS
        );

        verify(storyRepository).flush();

        assertThat(response.storyId()).isEqualTo(storyId);
        assertThat(response.webtoonId()).isEqualTo(webtoonId);
        assertThat(response.content())
                .isEqualTo("오늘 초코랑 공원에서 놀았어요!");
        assertThat(response.visibility()).isEqualTo("FRIENDS");
        assertThat(response.imageUrl())
                .isEqualTo("https://example.com/webtoon.png");
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void 스토리_내용만_수정할_수_있다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                "수정된 내용",
                null
        );

        Story story = createMockStory(storyId);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getContent()).thenReturn("수정된 내용");
        when(story.getVisibility()).thenReturn(StoryVisibility.PUBLIC);

        // when
        StoryUpdateResponse response =
                storyService.updateStory(userId, storyId, request);

        // then
        verify(story).update("수정된 내용", null);

        assertThat(response.content()).isEqualTo("수정된 내용");
        assertThat(response.visibility()).isEqualTo("PUBLIC");
    }

    @Test
    void 스토리_공개범위만_수정할_수_있다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                null,
                StoryVisibility.FRIENDS
        );

        Story story = createMockStory(storyId);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getContent()).thenReturn("기존 내용");
        when(story.getVisibility()).thenReturn(StoryVisibility.FRIENDS);

        // when
        StoryUpdateResponse response =
                storyService.updateStory(userId, storyId, request);

        // then
        verify(story).update(null, StoryVisibility.FRIENDS);

        assertThat(response.content()).isEqualTo("기존 내용");
        assertThat(response.visibility()).isEqualTo("FRIENDS");
    }

    @Test
    void 존재하지_않는_스토리는_수정할_수_없다() {
        // given
        Long storyId = 999L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                "수정 내용",
                StoryVisibility.PUBLIC
        );

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.updateStory(userId, storyId, request)
        ).isInstanceOf(CustomException.class);

        verify(storyRepository, never()).flush();
        verifyNoInteractions(storageService);
    }

    @Test
    void 다른_사용자의_스토리는_수정할_수_없다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                "수정 내용",
                StoryVisibility.PUBLIC
        );

        Story story = mock(Story.class);
        User otherUser = mock(User.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getUser()).thenReturn(otherUser);
        when(otherUser.getId()).thenReturn(2L);

        // when & then
        assertThatThrownBy(() ->
                storyService.updateStory(userId, storyId, request)
        ).isInstanceOf(CustomException.class);

        verify(story, never()).update(any(), any());
        verify(storyRepository, never()).flush();
        verifyNoInteractions(storageService);
    }

    // 수정 테스트 공통 Mock 데이터
    private Story createMockStory(Long storyId) {
        Story story = mock(Story.class);

        when(story.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

        when(story.getWebtoon()).thenReturn(webtoon);
        when(webtoon.getId()).thenReturn(webtoonId);
        when(webtoon.getImageUrl()).thenReturn("test/webtoon.png");

        when(story.getId()).thenReturn(storyId);
        when(story.getUpdatedAt())
                .thenReturn(LocalDateTime.of(2026, 10, 29, 22, 37));

        return story;
    }


    @Test
    void 스토리_삭제에_성공한다() {
        // given
        Long storyId = 12L;

        Story story = mock(Story.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

        // when
        storyService.deleteStory(userId, storyId);

        // then
        verify(storyRepository).delete(story);
    }

    @Test
    void 존재하지_않는_스토리는_삭제할_수_없다() {
        // given
        Long storyId = 999L;

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.deleteStory(userId, storyId)
        ).isInstanceOf(CustomException.class);

        verify(storyRepository, never()).delete(any(Story.class));
    }

    @Test
    void 다른_사용자의_스토리는_삭제할_수_없다() {
        // given
        Long storyId = 12L;

        Story story = mock(Story.class);
        User otherUser = mock(User.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getUser()).thenReturn(otherUser);
        when(otherUser.getId()).thenReturn(2L);

        // when & then
        assertThatThrownBy(() ->
                storyService.deleteStory(userId, storyId)
        ).isInstanceOf(CustomException.class);

        verify(storyRepository, never()).delete(any(Story.class));
    }

    @Test
    void 스토리_좋아요_등록에_성공한다() {
        // given
        Long storyId = 12L;
        Story story = mock(Story.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(storyLikeRepository.existsByStory_IdAndUser_Id(storyId, userId))
                .thenReturn(false);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // when
        storyService.likeStory(userId, storyId);

        // then
        ArgumentCaptor<StoryLike> captor =
                ArgumentCaptor.forClass(StoryLike.class);

        verify(storyLikeRepository).save(captor.capture());

        StoryLike savedLike = captor.getValue();

        assertThat(savedLike.getStory()).isSameAs(story);
        assertThat(savedLike.getUser()).isSameAs(user);
    }

    @Test
    void 이미_좋아요를_누른_스토리는_중복_등록할_수_없다() {
        // given
        Long storyId = 12L;
        Story story = mock(Story.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(storyLikeRepository.existsByStory_IdAndUser_Id(storyId, userId))
                .thenReturn(true);

        // when & then
        assertThatThrownBy(() ->
                storyService.likeStory(userId, storyId)
        ).isInstanceOf(CustomException.class);

        verify(storyLikeRepository, never()).save(any(StoryLike.class));
        verifyNoInteractions(userRepository);
    }

    @Test
    void 존재하지_않는_스토리는_좋아요를_등록할_수_없다() {
        // given
        Long storyId = 999L;

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.likeStory(userId, storyId)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storyLikeRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void 스토리_좋아요_취소에_성공한다() {
        // given
        Long storyId = 12L;
        Story story = mock(Story.class);
        StoryLike storyLike = mock(StoryLike.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(storyLikeRepository.findByStory_IdAndUser_Id(storyId, userId))
                .thenReturn(Optional.of(storyLike));

        // when
        storyService.unlikeStory(userId, storyId);

        // then
        verify(storyLikeRepository).delete(storyLike);
    }

    @Test
    void 좋아요_내역이_없으면_취소할_수_없다() {
        // given
        Long storyId = 12L;
        Story story = mock(Story.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(storyLikeRepository.findByStory_IdAndUser_Id(storyId, userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.unlikeStory(userId, storyId)
        ).isInstanceOf(CustomException.class);

        verify(storyLikeRepository, never()).delete(any(StoryLike.class));
    }

    @Test
    void 존재하지_않는_스토리는_좋아요를_취소할_수_없다() {
        // given
        Long storyId = 999L;

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.unlikeStory(userId, storyId)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storyLikeRepository);
    }

    @Test
    void 내_스토리를_최신순으로_조회한다() {
        // given
        Story latest = createListMockStory(14L, 30);
        Story oldest = createListMockStory(13L, 29);

        when(storyRepository.findMyStoriesLatestFirst(
                eq(userId), any(PageRequest.class)
        )).thenReturn(List.of(latest, oldest));

        when(storageService.presignGet("test/webtoon.png"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        MyStoryListResponse response =
                storyService.getMyStories(userId, "latest", null, 20);

        // then
        assertThat(response.stories()).hasSize(2);
        assertThat(response.stories().get(0).storyId()).isEqualTo(14L);
        assertThat(response.stories().get(1).storyId()).isEqualTo(13L);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verify(storyRepository).findMyStoriesLatestFirst(
                eq(userId), eq(PageRequest.of(0, 21))
        );
    }

    @Test
    void 내_스토리를_오래된순으로_조회한다() {
        // given
        Story oldest = createListMockStory(13L, 29);
        Story latest = createListMockStory(14L, 30);

        when(storyRepository.findMyStoriesOldestFirst(
                eq(userId), any(PageRequest.class)
        )).thenReturn(List.of(oldest, latest));

        // when
        MyStoryListResponse response =
                storyService.getMyStories(userId, "oldest", null, 20);

        // then
        assertThat(response.stories()).hasSize(2);
        assertThat(response.stories().get(0).storyId()).isEqualTo(13L);
        assertThat(response.stories().get(1).storyId()).isEqualTo(14L);

        verify(storyRepository).findMyStoriesOldestFirst(
                eq(userId), eq(PageRequest.of(0, 21))
        );
    }

    @Test
    void 첫_페이지에서_다음_커서를_반환한다() {
        // given
        Story latest = createListMockStory(14L, 30);

        // 다음 페이지 존재 여부 확인용 스토리
        Story oldest = mock(Story.class);

        when(storyRepository.findMyStoriesLatestFirst(
                eq(userId), any(PageRequest.class)
        )).thenReturn(List.of(latest, oldest));

        // when
        MyStoryListResponse response =
                storyService.getMyStories(userId, "latest", null, 1);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.stories().get(0).storyId()).isEqualTo(14L);
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(14L);

        verify(storyRepository).findMyStoriesLatestFirst(
                eq(userId), eq(PageRequest.of(0, 2))
        );
    }

    @Test
    void 커서를_이용해_다음_페이지를_조회한다() {
        // given
        Story cursorStory = mock(Story.class);
        Story nextStory = createListMockStory(13L, 29);

        LocalDateTime cursorCreatedAt =
                LocalDateTime.of(2026, 10, 30, 15, 0);

        when(storyRepository.findById(14L))
                .thenReturn(Optional.of(cursorStory));

        when(cursorStory.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);
        when(cursorStory.getCreatedAt()).thenReturn(cursorCreatedAt);

        when(storyRepository.findMyStoriesLatest(
                eq(userId),
                eq(cursorCreatedAt),
                eq(14L),
                eq(PageRequest.of(0, 2))
        )).thenReturn(List.of(nextStory));

        // when
        MyStoryListResponse response =
                storyService.getMyStories(userId, "latest", 14L, 1);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.stories().get(0).storyId()).isEqualTo(13L);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
    }

    @Test
    void 스토리가_없으면_빈_목록을_반환한다() {
        // given
        when(storyRepository.findMyStoriesLatestFirst(
                eq(userId), any(PageRequest.class)
        )).thenReturn(List.of());

        // when
        MyStoryListResponse response =
                storyService.getMyStories(userId, "latest", null, 20);

        // then
        assertThat(response.stories()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verifyNoInteractions(storageService);
    }

    @Test
    void 잘못된_조회_조건이면_예외가_발생한다() {
        // when & then
        assertThatThrownBy(() ->
                storyService.getMyStories(userId, "abc", null, 20)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.getMyStories(userId, "latest", null, 0)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.getMyStories(userId, "latest", null, 101)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.getMyStories(userId, "latest", -1L, 20)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storyRepository);
    }

    @Test
    void 존재하지_않는_커서면_조회에_실패한다() {
        // given
        when(storyRepository.findById(999L))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.getMyStories(userId, "latest", 999L, 20)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));

        verify(storyRepository, never())
                .findMyStoriesLatest(anyLong(), any(), any(), any());
    }

    @Test
    void 다른_사용자의_스토리를_커서로_사용할_수_없다() {
        // given
        Story cursorStory = mock(Story.class);
        User otherUser = mock(User.class);

        when(storyRepository.findById(14L))
                .thenReturn(Optional.of(cursorStory));

        when(cursorStory.getUser()).thenReturn(otherUser);
        when(otherUser.getId()).thenReturn(2L);

        // when & then
        assertThatThrownBy(() ->
                storyService.getMyStories(userId, "latest", 14L, 20)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));
    }

    private Story createListMockStory(Long storyId, int day) {
        Story story = mock(Story.class);

        when(story.getId()).thenReturn(storyId);
        when(story.getCreatedAt())
                .thenReturn(LocalDateTime.of(2026, 10, day, 15, 0));

        when(story.getWebtoon()).thenReturn(webtoon);
        when(webtoon.getImageUrl()).thenReturn("test/webtoon.png");

        return story;
    }
}
