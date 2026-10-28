package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.story.dto.StoryListItemResponse;
import com.pettoon.backend.domain.story.dto.StoryListResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
import com.pettoon.backend.domain.story.repository.StoryCount;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoryFeedServiceTest {

    private static final Long VIEWER_ID = 1L;

    @Mock private StoryRepository storyRepository;
    @Mock private StoryLikeRepository storyLikeRepository;
    @Mock private StoryCommentRepository storyCommentRepository;
    @Mock private StorageService storageService;

    @InjectMocks
    private StoryFeedService service;

    private Story story(long id, long authorId, String imageKey) {
        User author = mock(User.class);
        lenient().when(author.getId()).thenReturn(authorId);
        Webtoon webtoon = mock(Webtoon.class);
        lenient().when(webtoon.getImageUrl()).thenReturn(imageKey);
        Story story = mock(Story.class);
        lenient().when(story.getId()).thenReturn(id);
        lenient().when(story.getUser()).thenReturn(author);
        lenient().when(story.getWebtoon()).thenReturn(webtoon);
        lenient().when(story.getContent()).thenReturn("내용" + id);
        lenient().when(story.getCreatedAt()).thenReturn(LocalDateTime.of(2026, 10, 28, 14, 30, 5, 123_000_000));
        return story;
    }

    private Pet pet(long id, long ownerId, String name, String profileKey) {
        User owner = mock(User.class);
        lenient().when(owner.getId()).thenReturn(ownerId);
        Pet pet = mock(Pet.class);
        lenient().when(pet.getId()).thenReturn(id);
        lenient().when(pet.getUser()).thenReturn(owner);
        lenient().when(pet.getName()).thenReturn(name);
        lenient().when(pet.getProfileImageKey()).thenReturn(profileKey);
        return pet;
    }

    private StoryCount count(long storyId, long total) {
        StoryCount count = mock(StoryCount.class);
        lenient().when(count.getStoryId()).thenReturn(storyId);
        lenient().when(count.getTotal()).thenReturn(total);
        return count;
    }

    @Test
    void 전체_피드는_반려동물_정보와_좋아요_댓글_수를_채워서_돌려준다() {
        Story first = story(30L, 10L, "dev/w/30.png");
        Story second = story(20L, 11L, "dev/w/20.png");
        Pet pet10 = pet(100L, 10L, "초코", "dev/pet/10.png");
        List<StoryCount> likeCounts = List.of(count(30L, 24L));
        List<StoryCount> commentCounts = List.of(count(30L, 5L), count(20L, 1L));
        when(storyRepository.findPublicFeed(eq(Long.MAX_VALUE), any(Pageable.class)))
                .thenReturn(List.of(first, second));
        when(storyRepository.findPetsByUserIds(any())).thenReturn(List.of(pet10));
        when(storyLikeRepository.countByStories(List.of(30L, 20L))).thenReturn(likeCounts);
        when(storyCommentRepository.countByStories(List.of(30L, 20L))).thenReturn(commentCounts);
        when(storyLikeRepository.findLikedStoryIds(VIEWER_ID, List.of(30L, 20L))).thenReturn(List.of(20L));
        when(storageService.presignGet(any())).thenAnswer(inv -> "https://signed/" + inv.getArgument(0));

        StoryListResponse response = service.getPublicFeed(VIEWER_ID, null, null);

        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
        assertThat(response.stories()).hasSize(2);
        StoryListItemResponse a = response.stories().get(0);
        assertThat(a.storyId()).isEqualTo(30L);
        assertThat(a.petId()).isEqualTo(100L);
        assertThat(a.petName()).isEqualTo("초코");
        assertThat(a.profileImageUrl()).isEqualTo("https://signed/dev/pet/10.png");
        assertThat(a.imageUrl()).isEqualTo("https://signed/dev/w/30.png");
        assertThat(a.content()).isEqualTo("내용30");
        assertThat(a.likeCount()).isEqualTo(24);
        assertThat(a.commentCount()).isEqualTo(5);
        assertThat(a.isLiked()).isFalse();
        assertThat(a.createdAt()).isEqualTo("2026-10-28T14:30:05");
        StoryListItemResponse b = response.stories().get(1);
        assertThat(b.likeCount()).isZero();
        assertThat(b.commentCount()).isEqualTo(1);
        assertThat(b.isLiked()).isTrue();
        // 반려동물이 없는 작성자도 목록에는 나온다
        assertThat(b.petId()).isNull();
        assertThat(b.petName()).isNull();
        assertThat(b.profileImageUrl()).isNull();
    }

    @Test
    void 한_건을_더_읽어_다음_페이지가_있는지_정하고_커서는_마지막_스토리_ID이다() {
        Story s3 = story(30L, 10L, "k3");
        Story s2 = story(20L, 10L, "k2");
        Story s1 = story(10L, 10L, "k1");
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(storyRepository.findPublicFeed(eq(40L), pageable.capture())).thenReturn(List.of(s3, s2, s1));
        when(storyRepository.findPetsByUserIds(any())).thenReturn(List.of());
        when(storyLikeRepository.countByStories(any())).thenReturn(List.of());
        when(storyCommentRepository.countByStories(any())).thenReturn(List.of());
        when(storyLikeRepository.findLikedStoryIds(eq(VIEWER_ID), any())).thenReturn(List.of());
        when(storageService.presignGet(any())).thenReturn("https://signed");

        StoryListResponse response = service.getPublicFeed(VIEWER_ID, 40L, 2);

        assertThat(pageable.getValue().getPageSize()).isEqualTo(3);
        assertThat(response.stories()).extracting(StoryListItemResponse::storyId).containsExactly(30L, 20L);
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(20L);
    }

    @Test
    void 결과가_없으면_빈_목록이고_다른_조회를_하지_않는다() {
        when(storyRepository.findFriendFeed(eq(VIEWER_ID), eq(Long.MAX_VALUE), any(Pageable.class)))
                .thenReturn(List.of());

        StoryListResponse response = service.getFriendFeed(VIEWER_ID, null, null);

        assertThat(response.stories()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
        verifyNoInteractions(storyLikeRepository, storyCommentRepository, storageService);
    }

    @Test
    void 기본_크기는_10이고_친구_피드는_내_ID와_커서로_조회한다() {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(storyRepository.findFriendFeed(eq(VIEWER_ID), eq(7L), pageable.capture())).thenReturn(List.of());

        service.getFriendFeed(VIEWER_ID, 7L, null);

        assertThat(pageable.getValue().getPageSize()).isEqualTo(StoryFeedService.DEFAULT_PAGE_SIZE + 1);
        verify(storyRepository).findFriendFeed(eq(VIEWER_ID), eq(7L), any(Pageable.class));
    }

    @Test
    void 크기가_범위를_벗어나면_400이다() {
        for (int size : new int[] {0, -1, StoryFeedService.MAX_PAGE_SIZE + 1}) {
            assertThatThrownBy(() -> service.getPublicFeed(VIEWER_ID, null, size))
                    .isInstanceOfSatisfying(CustomException.class, e ->
                            assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_INPUT));
            assertThatThrownBy(() -> service.getFriendFeed(VIEWER_ID, null, size))
                    .isInstanceOf(CustomException.class);
        }
        verifyNoInteractions(storyRepository);
    }
}
