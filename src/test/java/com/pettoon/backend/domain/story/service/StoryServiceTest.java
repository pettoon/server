
package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.notification.service.NotificationService;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.story.dto.*;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryLike;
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

    @Mock
    private UserBlockRepository userBlockRepository;

    @Mock
    private StoryCommentRepository storyCommentRepository;

    @Mock
    private NotificationService notificationService;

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
                "오늘은 초코랑 산책했어요!",
                StoryVisibility.PUBLIC,
                null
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
                .isEqualTo("오늘은 초코랑 산책했어요!");
        assertThat(story.getVisibility())
                .isEqualTo(StoryVisibility.PUBLIC);
        assertThat(story.isSourceImagesPrivate()).isFalse();

        verify(storageService).presignGet("test/webtoon.png");
    }


    @Test
    void 원본_사진을_비공개로_스토리를_등록할_수_있다() {
        // given
        StoryCreateRequest request = new StoryCreateRequest(
                webtoonId,
                "오늘은 초코랑 산책했어요!",
                StoryVisibility.PUBLIC,
                true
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
        when(savedStory.isSourceImagesPrivate()).thenReturn(true);
        when(savedStory.getCreatedAt())
                .thenReturn(LocalDateTime.of(2026, 10, 29, 22, 0));

        when(storyRepository.save(any(Story.class)))
                .thenReturn(savedStory);

        // when
        StoryCreateResponse response =
                storyService.createStory(userId, request);

        // then
        ArgumentCaptor<Story> captor =
                ArgumentCaptor.forClass(Story.class);

        verify(storyRepository).save(captor.capture());

        assertThat(captor.getValue().isSourceImagesPrivate()).isTrue();
        assertThat(response.sourceImagesPrivate()).isTrue();
    }

    @Test
    void 원본_사진을_비공개로_변경할_수_있다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                null,
                null,
                true
        );

        Story story = createMockStory(storyId);

        when(story.getVisibility()).thenReturn(StoryVisibility.PUBLIC);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.isSourceImagesPrivate()).thenReturn(true);

        // when
        StoryUpdateResponse response =
                storyService.updateStory(userId, storyId, request);

        // then
        verify(story).update(null, null, true);
        assertThat(response.sourceImagesPrivate()).isTrue();
    }

    @Test
    void 원본_사진을_공개로_변경할_수_있다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                null,
                null,
                false
        );

        Story story = createMockStory(storyId);

        when(story.getVisibility()).thenReturn(StoryVisibility.PUBLIC);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        // when
        StoryUpdateResponse response =
                storyService.updateStory(userId, storyId, request);

        // then
        verify(story).update(null, null, false);
        assertThat(response.sourceImagesPrivate()).isFalse();
    }

    @Test
    void 원본_사진_공개_설정을_전달하지_않으면_변경하지_않는다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                "수정된 내용",
                null,
                null
        );

        Story story = createMockStory(storyId);

        when(story.getVisibility()).thenReturn(StoryVisibility.PUBLIC);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getContent()).thenReturn("수정된 내용");
        when(story.isSourceImagesPrivate()).thenReturn(true);

        // when
        StoryUpdateResponse response =
                storyService.updateStory(userId, storyId, request);

        // then
        verify(story).update("수정된 내용", null, null);
        assertThat(response.sourceImagesPrivate()).isTrue();
    }




    @Test
    void 존재하지_않는_웹툰이면_등록에_실패한다() {
        // given
        StoryCreateRequest request = new StoryCreateRequest(
                999L,
                "오늘은 초코랑 산책했어요!",
                StoryVisibility.PUBLIC,
                null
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
                "오늘은 초코랑 산책했어요!",
                StoryVisibility.PUBLIC,
                null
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
                "오늘은 초코랑 산책했어요!",
                StoryVisibility.PUBLIC,
                null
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
                "수정된 내용",
                StoryVisibility.FRIENDS,
                null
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
                request.content(),
                request.visibility(),
                request.sourceImagesPrivate()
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
                null,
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
        verify(story).update("수정된 내용", null,null);

        assertThat(response.content()).isEqualTo("수정된 내용");
        assertThat(response.visibility()).isEqualTo("PUBLIC");
    }

    @Test
    void 스토리_공개범위만_수정할_수_있다() {
        // given
        Long storyId = 12L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                null,
                StoryVisibility.FRIENDS,
                null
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
        verify(story).update(null, StoryVisibility.FRIENDS,null);

        assertThat(response.content()).isEqualTo("기존 내용");
        assertThat(response.visibility()).isEqualTo("FRIENDS");
    }

    @Test
    void 존재하지_않는_스토리는_수정할_수_없다() {
        // given
        Long storyId = 999L;

        StoryUpdateRequest request = new StoryUpdateRequest(
                "수정된 내용",
                StoryVisibility.FRIENDS,
                null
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
                "수정된 내용",
                StoryVisibility.FRIENDS,
                null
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

        verify(story, never()).update(any(), any(), any());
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
        User storyAuthor = mock(User.class);

        // 스토리 작성자는 2번 사용자
        when(story.getUser()).thenReturn(storyAuthor);
        when(storyAuthor.getId()).thenReturn(2L);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(storyLikeRepository.existsByStory_IdAndUser_Id(storyId, userId))
                .thenReturn(false);

        // 좋아요를 누르는 사용자는 1번 사용자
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

        // 좋아요 알림 생성 검증
        verify(notificationService).createNotification(
                storyAuthor,
                user,
                story,
                NotificationType.LIKE,
                null
        );
    }


    @Test
    void 이미_좋아요를_누른_스토리는_중복_등록할_수_없다() {
        // given
        Long storyId = 12L;
        Story story = mock(Story.class);

        when(story.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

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
        verifyNoInteractions(notificationService);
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
        verifyNoInteractions(notificationService);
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


    // ==============================
    // Issue #35 전체 스토리 목록 조회
    // ==============================

    @Test
    void 전체_공개_스토리_첫_페이지를_조회한다() {
        // given
        Long userId = 1L;
        Story story = createPublicListStory(14L);

        when(storyRepository.findPublicStoriesFirst(
                eq(userId),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        )).thenReturn(List.of(story));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        when(storyLikeRepository.countByStory_Id(14L))
                .thenReturn(3L);

        when(storyLikeRepository.existsByStory_IdAndUser_Id(14L, userId))
                .thenReturn(true);

        // when
        StoryListResponse response =
                storyService.getAllStories(userId, null, 20);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        StoryListItemResponse item = response.stories().get(0);

        assertThat(item.storyId()).isEqualTo(14L);
        assertThat(item.petId()).isEqualTo(2L);
        assertThat(item.petName()).isEqualTo("콩이");
        assertThat(item.imageUrl())
                .isEqualTo("https://example.com/webtoon.png");
        assertThat(item.likeCount()).isEqualTo(3);
        assertThat(item.commentCount()).isZero();
        assertThat(item.isLiked()).isTrue();
    }

    @Test
    void 다음_페이지가_있으면_nextCursor를_반환한다() {
        // given
        Story firstStory = createPublicListStory(14L);

        // 두 번째 스토리는 hasNext 판단에만 사용
        Story extraStory = mock(Story.class);

        when(storyRepository.findPublicStoriesFirst(
                eq(1L),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        )).thenReturn(List.of(firstStory, extraStory));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListResponse response =
                storyService.getAllStories(1L, null, 1);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.stories().get(0).storyId()).isEqualTo(14L);
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(14L);

        verify(storyRepository).findPublicStoriesFirst(
                eq(1L),
                eq(StoryVisibility.PUBLIC),
                argThat(pageable -> pageable.getPageSize() == 2)
        );
    }

    @Test
    void 커서를_사용하여_다음_페이지를_조회한다() {
        // given
        Long userId = 1L;
        Long cursor = 14L;
        LocalDateTime cursorCreatedAt =
                LocalDateTime.of(2026, 10, 30, 15, 0);

        Story cursorStory = mock(Story.class);

        User cursorAuthor = mock(User.class);

        when(cursorStory.getUser()).thenReturn(cursorAuthor);
        when(cursorAuthor.getId()).thenReturn(2L);

        Story nextStory = createPublicListStory(13L);

        when(storyRepository.findById(cursor))
                .thenReturn(java.util.Optional.of(cursorStory));

        when(cursorStory.getVisibility())
                .thenReturn(StoryVisibility.PUBLIC);

        when(cursorStory.getCreatedAt())
                .thenReturn(cursorCreatedAt);

        when(storyRepository.findPublicStoriesNext(
                eq(userId),
                eq(StoryVisibility.PUBLIC),
                eq(cursorCreatedAt),
                eq(cursor),
                any(PageRequest.class)
        )).thenReturn(List.of(nextStory));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListResponse response =
                storyService.getAllStories(userId, cursor, 1);

        // then
        assertThat(response.stories()).hasSize(1);
        assertThat(response.stories().get(0).storyId()).isEqualTo(13L);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verify(storyRepository).findPublicStoriesNext(
                eq(userId),
                eq(StoryVisibility.PUBLIC),
                eq(cursorCreatedAt),
                eq(cursor),
                any(PageRequest.class)
        );
    }

    @Test
    void 전체_스토리_조회는_PUBLIC_스토리만_요청한다() {
        // given
        when(storyRepository.findPublicStoriesFirst(
                eq(1L),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        )).thenReturn(List.of());

        // when
        StoryListResponse response =
                storyService.getAllStories(1L, null, 20);

        // then
        assertThat(response.stories()).isEmpty();

        verify(storyRepository).findPublicStoriesFirst(
                eq(1L),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        );
    }

    @Test
    void 조회_개수가_범위를_벗어나면_예외가_발생한다() {
        assertThatThrownBy(() ->
                storyService.getAllStories(1L, null, 0)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.getAllStories(1L, null, 101)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storyRepository);
    }

    @Test
    void 커서가_0_이하이면_예외가_발생한다() {
        assertThatThrownBy(() ->
                storyService.getAllStories(1L, 0L, 20)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.getAllStories(1L, -1L, 20)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storyRepository);
    }

    @Test
    void 존재하지_않거나_비공개인_스토리는_커서로_사용할_수_없다() {
        // 존재하지 않는 스토리
        when(storyRepository.findById(999L))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() ->
                storyService.getAllStories(1L, 999L, 20)
        ).isInstanceOf(CustomException.class);

        // FRIENDS 스토리
        Story friendsStory = mock(Story.class);

        when(friendsStory.getVisibility())
                .thenReturn(StoryVisibility.FRIENDS);

        when(storyRepository.findById(15L))
                .thenReturn(java.util.Optional.of(friendsStory));

        assertThatThrownBy(() ->
                storyService.getAllStories(1L, 15L, 20)
        ).isInstanceOf(CustomException.class);

        verify(storyRepository, never()).findPublicStoriesNext(
                anyLong(),
                any(),
                any(),
                any(),
                any()
        );
    }

    // 전체 스토리 조회 테스트용 Mock 데이터
    private Story createPublicListStory(Long storyId) {
        Story story = mock(Story.class);
        Webtoon webtoon = mock(Webtoon.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        Pet pet = mock(Pet.class);
        User author = mock(User.class);

        // 스토리 작성자
        when(story.getUser()).thenReturn(author);
        when(author.getId()).thenReturn(2L);

        // 스토리 정보
        when(story.getId()).thenReturn(storyId);
        when(story.getWebtoon()).thenReturn(webtoon);
        when(story.getContent()).thenReturn("오늘 산책했어요!");
        when(story.getCreatedAt()).thenReturn(
                LocalDateTime.of(2026, 10, 30, 15, 0)
        );

        // 웹툰 정보
        when(webtoon.getImageUrl()).thenReturn("webtoon-key");
        when(webtoon.getGeneration()).thenReturn(generation);

        // 반려동물 정보
        when(generation.getPet()).thenReturn(pet);

        when(pet.getId()).thenReturn(2L);
        when(pet.getName()).thenReturn("콩이");

        return story;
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

    @Test
    void 본인_스토리_상세_조회에_성공한다() {
        // given
        Long storyId = 12L;

        Story story = mock(Story.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        Pet pet = mock(Pet.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        // 스토리 작성자
        when(story.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

        // 스토리 정보
        when(story.getId()).thenReturn(storyId);
        when(story.getContent()).thenReturn("오늘 산책했어요!");
        when(story.getCreatedAt()).thenReturn(
                LocalDateTime.of(2026, 11, 10, 15, 30)
        );

        // 웹툰 정보
        when(story.getWebtoon()).thenReturn(webtoon);
        when(webtoon.getImageUrl()).thenReturn("webtoon-key");
        when(webtoon.getGeneration()).thenReturn(generation);

        // 반려동물 정보
        when(generation.getPet()).thenReturn(pet);
        when(pet.getId()).thenReturn(3L);
        when(pet.getName()).thenReturn("초코");
        when(pet.getProfileImageKey()).thenReturn("profile-key");

        // 이미지 URL 변환
        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        when(storageService.presignGet("profile-key"))
                .thenReturn("https://example.com/profile.png");

        // 좋아요 및 댓글 정보
        when(storyLikeRepository.countByStory_Id(storyId))
                .thenReturn(5L);

        when(storyCommentRepository.countByStory_Id(storyId))
                .thenReturn(3L);

        when(storyLikeRepository.existsByStory_IdAndUser_Id(storyId, userId))
                .thenReturn(true);

        // when
        StoryListItemResponse response =
                storyService.getStoryDetail(userId, storyId);

        // then
        assertThat(response.storyId()).isEqualTo(12L);
        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.petId()).isEqualTo(3L);
        assertThat(response.petName()).isEqualTo("초코");
        assertThat(response.profileImageUrl())
                .isEqualTo("https://example.com/profile.png");
        assertThat(response.imageUrl())
                .isEqualTo("https://example.com/webtoon.png");
        assertThat(response.content()).isEqualTo("오늘 산책했어요!");
        assertThat(response.likeCount()).isEqualTo(5);
        assertThat(response.commentCount()).isEqualTo(3);
        assertThat(response.isLiked()).isTrue();
        assertThat(response.createdAt())
                .isEqualTo("2026-11-10T15:30");

        // 본인 스토리는 접근 권한 검증을 수행하지 않음
        verifyNoInteractions(userBlockRepository);
        verify(storyRepository, never())
                .existsAccessibleFriendStory(anyLong(), anyLong(), any());
    }

    @Test
    void 다른_사용자의_PUBLIC_스토리_상세_조회에_성공한다() {
        // given
        Long storyId = 12L;
        Long authorId = 2L;

        Story story = mock(Story.class);
        User author = mock(User.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        Pet pet = mock(Pet.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        // 작성자 정보
        when(story.getUser()).thenReturn(author);
        when(author.getId()).thenReturn(authorId);

        // 공개 범위
        when(story.getVisibility())
                .thenReturn(StoryVisibility.PUBLIC);

        // 차단 관계 없음
        when(userBlockRepository
                .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                        userId, authorId, authorId, userId
                )).thenReturn(false);

        // 스토리 정보
        when(story.getId()).thenReturn(storyId);
        when(story.getContent()).thenReturn("오늘 공원에서 놀았어요!");
        when(story.getCreatedAt()).thenReturn(
                LocalDateTime.of(2026, 11, 10, 15, 30)
        );

        // 웹툰 및 반려동물 정보
        when(story.getWebtoon()).thenReturn(webtoon);
        when(webtoon.getImageUrl()).thenReturn("webtoon-key");
        when(webtoon.getGeneration()).thenReturn(generation);
        when(generation.getPet()).thenReturn(pet);
        when(pet.getId()).thenReturn(3L);
        when(pet.getName()).thenReturn("초코");

        // 이미지 URL
        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // 좋아요 및 댓글
        when(storyLikeRepository.countByStory_Id(storyId))
                .thenReturn(5L);

        when(storyCommentRepository.countByStory_Id(storyId))
                .thenReturn(3L);

        when(storyLikeRepository.existsByStory_IdAndUser_Id(storyId, userId))
                .thenReturn(false);

        // when
        StoryListItemResponse response =
                storyService.getStoryDetail(userId, storyId);

        // then
        assertThat(response.storyId()).isEqualTo(storyId);
        assertThat(response.userId()).isEqualTo(authorId);
        assertThat(response.petName()).isEqualTo("초코");
        assertThat(response.content()).isEqualTo("오늘 공원에서 놀았어요!");
        assertThat(response.likeCount()).isEqualTo(5);
        assertThat(response.commentCount()).isEqualTo(3);
        assertThat(response.isLiked()).isFalse();

        // 차단 관계 확인이 수행되었는지 검증
        verify(userBlockRepository)
                .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                        userId, authorId, authorId, userId
                );

        // PUBLIC 스토리는 친구 관계 검사가 필요 없음
        verify(storyRepository, never())
                .existsAccessibleFriendStory(anyLong(), anyLong(), any());
    }

    @Test
    void 맞팔로우한_사용자의_FRIENDS_스토리_상세_조회에_성공한다() {
        // given
        Long storyId = 12L;
        Long authorId = 2L;

        Story story = createPublicListStory(storyId);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getVisibility())
                .thenReturn(StoryVisibility.FRIENDS);

        // 맞팔로우 및 차단 관계 검증 통과
        when(storyRepository.existsAccessibleFriendStory(
                userId, storyId, StoryVisibility.FRIENDS
        )).thenReturn(true);

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListItemResponse response =
                storyService.getStoryDetail(userId, storyId);

        // then
        assertThat(response.storyId()).isEqualTo(storyId);
        assertThat(response.userId()).isEqualTo(authorId);
        assertThat(response.petName()).isEqualTo("콩이");
        assertThat(response.imageUrl())
                .isEqualTo("https://example.com/webtoon.png");

        verify(storyRepository).existsAccessibleFriendStory(
                userId, storyId, StoryVisibility.FRIENDS
        );
    }

    @Test
    void 맞팔로우하지_않은_FRIENDS_스토리는_조회할_수_없다() {
        // given
        Long storyId = 12L;
        Long authorId = 2L;

        Story story = mock(Story.class);
        User author = mock(User.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getUser()).thenReturn(author);
        when(author.getId()).thenReturn(authorId);

        when(story.getVisibility())
                .thenReturn(StoryVisibility.FRIENDS);

        when(storyRepository.existsAccessibleFriendStory(
                userId, storyId, StoryVisibility.FRIENDS
        )).thenReturn(false);

        // when & then
        assertThatThrownBy(() ->
                storyService.getStoryDetail(userId, storyId)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));

        verifyNoInteractions(storageService);
        verifyNoInteractions(storyLikeRepository);
        verifyNoInteractions(storyCommentRepository);
    }

    @Test
    void 차단_관계가_있는_사용자의_스토리는_조회할_수_없다() {
        // given
        Long storyId = 12L;
        Long authorId = 2L;

        Story story = mock(Story.class);
        User author = mock(User.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getUser()).thenReturn(author);
        when(author.getId()).thenReturn(authorId);

        // 양방향 차단 관계 존재
        when(userBlockRepository
                .existsByBlocker_IdAndBlocked_IdOrBlocker_IdAndBlocked_Id(
                        userId, authorId, authorId, userId
                )).thenReturn(true);

        // when & then
        assertThatThrownBy(() ->
                storyService.getStoryDetail(userId, storyId)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));

        verify(storyRepository, never())
                .existsAccessibleFriendStory(anyLong(), anyLong(), any());

        verifyNoInteractions(storageService);
        verifyNoInteractions(storyLikeRepository);
        verifyNoInteractions(storyCommentRepository);
    }

    @Test
    void 존재하지_않는_스토리는_상세_조회할_수_없다() {
        // given
        Long storyId = 999L;

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                storyService.getStoryDetail(userId, storyId)
        ).isInstanceOf(CustomException.class)
                .satisfies(e -> assertThat(
                        ((CustomException) e).getCustomErrorCode()
                ).isEqualTo(CustomErrorCode.STORY_NOT_FOUND));

        verifyNoInteractions(userBlockRepository);
        verifyNoInteractions(storageService);
        verifyNoInteractions(storyLikeRepository);
        verifyNoInteractions(storyCommentRepository);
    }

    @Test
    void 본인의_FRIENDS_스토리는_조회할_수_있다() {
        // given
        Long storyId = 12L;

        Story story = mock(Story.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        Pet pet = mock(Pet.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

        when(story.getId()).thenReturn(storyId);
        when(story.getContent()).thenReturn("친구 공개 스토리");
        when(story.getCreatedAt()).thenReturn(
                LocalDateTime.of(2026, 11, 10, 15, 30)
        );

        when(story.getWebtoon()).thenReturn(webtoon);
        when(webtoon.getImageUrl()).thenReturn("webtoon-key");
        when(webtoon.getGeneration()).thenReturn(generation);

        when(generation.getPet()).thenReturn(pet);
        when(pet.getId()).thenReturn(3L);
        when(pet.getName()).thenReturn("초코");

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListItemResponse response =
                storyService.getStoryDetail(userId, storyId);

        // then
        assertThat(response.storyId()).isEqualTo(storyId);
        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.content()).isEqualTo("친구 공개 스토리");

        verifyNoInteractions(userBlockRepository);

        verify(storyRepository, never())
                .existsAccessibleFriendStory(anyLong(), anyLong(), any());
    }


    // ==========================================
    // Issue #87 원본 사진 공개/비공개 조회 테스트
    // ==========================================

    @Test
    void 전체_목록에서_원본_사진이_공개되면_URL을_반환한다() {
        // given
        Story story = createPublicListStory(14L);

        WebtoonGeneration generation =
                story.getWebtoon().getGeneration();

        when(generation.getSourceImageUrls())
                .thenReturn(List.of("source1", "source2", "source3"));

        when(storyRepository.findPublicStoriesFirst(
                eq(userId),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        )).thenReturn(List.of(story));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        when(storageService.presignGet("source1"))
                .thenReturn("https://example.com/source1.png");
        when(storageService.presignGet("source2"))
                .thenReturn("https://example.com/source2.png");
        when(storageService.presignGet("source3"))
                .thenReturn("https://example.com/source3.png");

        // when
        StoryListResponse response =
                storyService.getAllStories(userId, null, 20);

        // then
        StoryListItemResponse item = response.stories().get(0);

        assertThat(item.sourceImagesPrivate()).isFalse();
        assertThat(item.sourceImageUrls()).containsExactly(
                "https://example.com/source1.png",
                "https://example.com/source2.png",
                "https://example.com/source3.png"
        );
    }

    @Test
    void 전체_목록은_축소본이_있으면_만화와_프로필_모두_축소본_주소를_내려준다() {
        // given
        Story story = createPublicListStory(14L);
        Webtoon listWebtoon = story.getWebtoon();
        Pet pet = listWebtoon.getGeneration().getPet();

        when(listWebtoon.getThumbnailKey()).thenReturn("webtoon-key-thumb.jpg");
        when(pet.getProfileImageKey()).thenReturn("profile-key");
        when(pet.getProfileThumbnailKey()).thenReturn("profile-key-thumb.jpg");

        when(storyRepository.findPublicStoriesFirst(
                eq(userId),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        )).thenReturn(List.of(story));

        when(storageService.presignGet("webtoon-key-thumb.jpg"))
                .thenReturn("https://example.com/webtoon-thumb.jpg");
        when(storageService.presignGet("profile-key-thumb.jpg"))
                .thenReturn("https://example.com/profile-thumb.jpg");

        // when
        StoryListItemResponse item = storyService.getAllStories(userId, null, 20).stories().get(0);

        // then
        assertThat(item.imageUrl()).isEqualTo("https://example.com/webtoon-thumb.jpg");
        assertThat(item.profileImageUrl()).isEqualTo("https://example.com/profile-thumb.jpg");
        verify(storageService, never()).presignGet("webtoon-key");
        verify(storageService, never()).presignGet("profile-key");
    }

    @Test
    void 전체_목록은_축소본이_없으면_원본_주소를_내려준다() {
        // given
        Story story = createPublicListStory(14L);
        Pet pet = story.getWebtoon().getGeneration().getPet();
        when(pet.getProfileImageKey()).thenReturn("profile-key");

        when(storyRepository.findPublicStoriesFirst(
                eq(userId),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        )).thenReturn(List.of(story));

        when(storageService.presignGet("webtoon-key")).thenReturn("https://example.com/webtoon.png");
        when(storageService.presignGet("profile-key")).thenReturn("https://example.com/profile.png");

        // when
        StoryListItemResponse item = storyService.getAllStories(userId, null, 20).stories().get(0);

        // then
        assertThat(item.imageUrl()).isEqualTo("https://example.com/webtoon.png");
        assertThat(item.profileImageUrl()).isEqualTo("https://example.com/profile.png");
    }

    @Test
    void 내_스토리_목록은_축소본이_있으면_축소본_주소를_내려준다() {
        // given
        Story story = createListMockStory(14L, 30);
        when(webtoon.getThumbnailKey()).thenReturn("test/webtoon-thumb.jpg");

        when(storyRepository.findMyStoriesLatestFirst(eq(userId), any(PageRequest.class)))
                .thenReturn(List.of(story));
        when(storageService.presignGet("test/webtoon-thumb.jpg"))
                .thenReturn("https://example.com/webtoon-thumb.jpg");

        // when
        MyStoryListResponse response = storyService.getMyStories(userId, "latest", null, 20);

        // then
        assertThat(response.stories().get(0).imageUrl()).isEqualTo("https://example.com/webtoon-thumb.jpg");
        verify(storageService, never()).presignGet("test/webtoon.png");
    }

    @Test
    void 스토리_상세는_만화는_원본_프로필은_축소본_주소를_내려준다() {
        // given
        Long storyId = 12L;
        Story story = mock(Story.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        Pet pet = mock(Pet.class);

        when(storyRepository.findById(storyId)).thenReturn(Optional.of(story));
        when(story.getId()).thenReturn(storyId);
        when(story.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);
        when(story.getWebtoon()).thenReturn(webtoon);
        when(story.getContent()).thenReturn("오늘 산책했어요!");
        when(story.getCreatedAt()).thenReturn(LocalDateTime.of(2026, 11, 10, 15, 30));
        when(webtoon.getImageUrl()).thenReturn("webtoon-key");
        when(webtoon.getGeneration()).thenReturn(generation);
        when(generation.getPet()).thenReturn(pet);
        when(pet.getId()).thenReturn(3L);
        when(pet.getName()).thenReturn("초코");
        when(pet.getProfileImageKey()).thenReturn("profile-key");
        when(pet.getProfileThumbnailKey()).thenReturn("profile-key-thumb.jpg");

        when(storageService.presignGet("webtoon-key")).thenReturn("https://example.com/webtoon.png");
        when(storageService.presignGet("profile-key-thumb.jpg")).thenReturn("https://example.com/profile-thumb.jpg");

        // when
        StoryListItemResponse response = storyService.getStoryDetail(userId, storyId);

        // then: 상세의 만화는 원본, 작은 프로필은 축소본
        assertThat(response.imageUrl()).isEqualTo("https://example.com/webtoon.png");
        assertThat(response.profileImageUrl()).isEqualTo("https://example.com/profile-thumb.jpg");
    }

    @Test
    void 전체_목록에서_원본_사진이_비공개면_빈_배열을_반환한다() {
        // given
        Story story = createPublicListStory(14L);

        when(story.isSourceImagesPrivate()).thenReturn(true);

        when(storyRepository.findPublicStoriesFirst(
                eq(userId),
                eq(StoryVisibility.PUBLIC),
                any(PageRequest.class)
        )).thenReturn(List.of(story));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListResponse response =
                storyService.getAllStories(userId, null, 20);

        // then
        StoryListItemResponse item = response.stories().get(0);

        assertThat(item.sourceImagesPrivate()).isTrue();
        assertThat(item.sourceImageUrls()).isEmpty();

        verify(storageService, never()).presignGet("source1");
        verify(storageService, never()).presignGet("source2");
        verify(storageService, never()).presignGet("source3");
    }

    @Test
    void 친구_목록에서_원본_사진이_비공개면_빈_배열을_반환한다() {
        // given
        Story story = createPublicListStory(14L);

        when(story.isSourceImagesPrivate()).thenReturn(true);

        when(storyRepository.findFriendStoriesFirst(
                eq(userId),
                eq(StoryVisibility.FRIENDS),
                any(PageRequest.class)
        )).thenReturn(List.of(story));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListResponse response =
                storyService.getFriendStories(userId, null, 20);

        // then
        StoryListItemResponse item = response.stories().get(0);

        assertThat(item.sourceImagesPrivate()).isTrue();
        assertThat(item.sourceImageUrls()).isEmpty();
    }

    @Test
    void 상세_조회에서_원본_사진이_공개되면_URL을_반환한다() {
        // given
        Long storyId = 12L;

        Story story = createPublicListStory(storyId);

        WebtoonGeneration generation =
                story.getWebtoon().getGeneration();

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getVisibility())
                .thenReturn(StoryVisibility.PUBLIC);

        when(generation.getSourceImageUrls())
                .thenReturn(List.of("source1", "source2", "source3"));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        when(storageService.presignGet("source1"))
                .thenReturn("https://example.com/source1.png");
        when(storageService.presignGet("source2"))
                .thenReturn("https://example.com/source2.png");
        when(storageService.presignGet("source3"))
                .thenReturn("https://example.com/source3.png");

        // when
        StoryListItemResponse response =
                storyService.getStoryDetail(userId, storyId);

        // then
        assertThat(response.sourceImagesPrivate()).isFalse();
        assertThat(response.sourceImageUrls()).containsExactly(
                "https://example.com/source1.png",
                "https://example.com/source2.png",
                "https://example.com/source3.png"
        );
    }

    @Test
    void 작성자_본인도_원본_사진이_비공개면_빈_배열을_반환한다() {
        // given
        Long storyId = 12L;

        Story story = mock(Story.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        Pet pet = mock(Pet.class);

        when(storyRepository.findById(storyId))
                .thenReturn(Optional.of(story));

        when(story.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

        when(story.getId()).thenReturn(storyId);
        when(story.isSourceImagesPrivate()).thenReturn(true);

        when(story.getWebtoon()).thenReturn(webtoon);
        when(webtoon.getImageUrl()).thenReturn("webtoon-key");
        when(webtoon.getGeneration()).thenReturn(generation);

        when(generation.getPet()).thenReturn(pet);
        when(pet.getId()).thenReturn(3L);
        when(pet.getName()).thenReturn("초코");

        when(story.getCreatedAt())
                .thenReturn(LocalDateTime.of(2026, 11, 10, 15, 30));

        when(storageService.presignGet("webtoon-key"))
                .thenReturn("https://example.com/webtoon.png");

        // when
        StoryListItemResponse response =
                storyService.getStoryDetail(userId, storyId);

        // then
        assertThat(response.sourceImagesPrivate()).isTrue();
        assertThat(response.sourceImageUrls()).isEmpty();

        verifyNoInteractions(userBlockRepository);
        verify(storageService, never()).presignGet("source1");
        verify(storageService, never()).presignGet("source2");
        verify(storageService, never()).presignGet("source3");
    }

}
