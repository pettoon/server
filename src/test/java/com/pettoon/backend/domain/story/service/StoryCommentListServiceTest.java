
package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.story.dto.StoryCommentListResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.entity.StoryComment;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoryCommentListServiceTest {

    @Mock private StoryRepository storyRepository;
    @Mock private StoryCommentRepository storyCommentRepository;
    @Mock private StoryLikeRepository storyLikeRepository;
    @Mock private WebtoonRepository webtoonRepository;
    @Mock private UserRepository userRepository;
    @Mock private PetRepository petRepository;
    @Mock private StorageService storageService;
    @Mock private UserBlockRepository userBlockRepository;

    @InjectMocks
    private StoryService storyService;

    private static final Long STORY_ID = 14L;
    private static final Long USER_ID = 1L;

    @Test
    void 댓글이_없으면_빈_목록을_반환한다() {
        givenStoryExists();

        when(storyCommentRepository.findRootCommentsFirst(
                eq(STORY_ID),
                eq(USER_ID),
                any(Pageable.class)
        )).thenReturn(List.of());

        StoryCommentListResponse response =
                storyService.getComments(USER_ID, STORY_ID, null, 20);

        assertThat(response.comments()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verify(storyCommentRepository, never())
                .findRepliesByParentIds(anyList(), anyLong());
    }

    @Test
    void 일반_댓글을_조회한다() {
        givenStoryExists();

        StoryComment comment = mockComment(12L, 1L, "첫 번째 댓글", null);

        when(storyCommentRepository.findRootCommentsFirst(
                eq(STORY_ID),
                eq(USER_ID),
                any(Pageable.class)
        )).thenReturn(List.of(comment));

        when(storyCommentRepository.findRepliesByParentIds(
                List.of(12L),
                USER_ID
        )).thenReturn(List.of());

        givenPets(1L);

        StoryCommentListResponse response =
                storyService.getComments(USER_ID, STORY_ID, null, 20);

        assertThat(response.comments()).hasSize(1);
        assertThat(response.comments().get(0).commentId()).isEqualTo(12L);
        assertThat(response.comments().get(0).content()).isEqualTo("첫 번째 댓글");
        assertThat(response.comments().get(0).replyCount()).isZero();
        assertThat(response.comments().get(0).replies()).isEmpty();
        assertThat(response.comments().get(0).isOwner()).isTrue();
    }

    @Test
    void 일반_댓글_아래에_대댓글을_묶어_반환한다() {
        givenStoryExists();

        StoryComment root = mockComment(13L, 1L, "일반 댓글", null);
        StoryComment reply = mockComment(14L, 2L, "대댓글", root);

        when(storyCommentRepository.findRootCommentsFirst(
                eq(STORY_ID),
                eq(USER_ID),
                any(Pageable.class)
        )).thenReturn(List.of(root));

        when(storyCommentRepository.findRepliesByParentIds(
                List.of(13L),
                USER_ID
        )).thenReturn(List.of(reply));
        givenPets(1L, 2L);

        StoryCommentListResponse response =
                storyService.getComments(USER_ID, STORY_ID, null, 20);

        assertThat(response.comments()).hasSize(1);
        assertThat(response.comments().get(0).replyCount()).isEqualTo(1);
        assertThat(response.comments().get(0).replies()).hasSize(1);

        var replyResponse = response.comments().get(0).replies().get(0);

        assertThat(replyResponse.commentId()).isEqualTo(14L);
        assertThat(replyResponse.parentCommentId()).isEqualTo(13L);
        assertThat(replyResponse.content()).isEqualTo("대댓글");
        assertThat(replyResponse.isOwner()).isFalse();
    }

    @Test
    void 다음_페이지가_있으면_커서를_반환한다() {
        givenStoryExists();

        StoryComment first = mockComment(12L, 1L, "첫 댓글", null);
        StoryComment second = mock(StoryComment.class);

        when(storyCommentRepository.findRootCommentsFirst(
                eq(STORY_ID),
                eq(USER_ID),
                any(Pageable.class)
        )).thenReturn(List.of(first, second));

        when(storyCommentRepository.findRepliesByParentIds(
                List.of(12L),
                USER_ID
        )).thenReturn(List.of());

        givenPets(1L);

        StoryCommentListResponse response =
                storyService.getComments(USER_ID, STORY_ID, null, 1);

        assertThat(response.comments()).hasSize(1);
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(12L);
    }

    @Test
    void 커서로_다음_페이지를_조회한다() {
        // given
        givenStoryExists();

        Story cursorStory = mock(Story.class);
        StoryComment cursorComment = mock(StoryComment.class);
        User cursorAuthor = mock(User.class);

        LocalDateTime cursorCreatedAt =
                LocalDateTime.of(2026, 10, 30, 12, 0);

        when(storyCommentRepository.findById(12L))
                .thenReturn(Optional.of(cursorComment));

        when(cursorComment.getStory())
                .thenReturn(cursorStory);

        when(cursorStory.getId())
                .thenReturn(STORY_ID);

        when(cursorComment.getUser())
                .thenReturn(cursorAuthor);

        when(cursorAuthor.getId())
                .thenReturn(USER_ID);

        when(cursorComment.getCreatedAt())
                .thenReturn(cursorCreatedAt);

        when(cursorComment.getId()).thenReturn(12L);

        StoryComment next =
                mockComment(13L, 1L, "다음 댓글", null);

        when(storyCommentRepository.findRootCommentsNext(
                eq(STORY_ID),
                eq(USER_ID),
                eq(cursorCreatedAt),
                eq(12L),
                any(Pageable.class)
        )).thenReturn(List.of(next));

        when(storyCommentRepository.findRepliesByParentIds(
                eq(List.of(13L)),
                eq(USER_ID)
        )).thenReturn(List.of());

        givenPets(1L);

        // when
        StoryCommentListResponse response =
                storyService.getComments(USER_ID, STORY_ID, 12L, 1);

        // then
        assertThat(response.comments()).hasSize(1);
        assertThat(response.comments().get(0).commentId())
                .isEqualTo(13L);

        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();

        verify(storyCommentRepository).findRootCommentsNext(
                eq(STORY_ID),
                eq(USER_ID),
                eq(cursorCreatedAt),
                eq(12L),
                any(Pageable.class)
        );
    }

    @Test
    void 존재하지_않는_스토리면_예외가_발생한다() {
        when(storyRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() ->
                storyService.getComments(USER_ID, 999L, null, 20)
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 잘못된_페이지_크기면_예외가_발생한다() {
        givenStoryExists();

        assertThatThrownBy(() ->
                storyService.getComments(USER_ID, STORY_ID, null, 0)
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.getComments(USER_ID, STORY_ID, null, 101)
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 존재하지_않는_커서면_예외가_발생한다() {
        givenStoryExists();

        when(storyCommentRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                storyService.getComments(USER_ID, STORY_ID, 999L, 20)
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 다른_스토리의_댓글을_커서로_사용할_수_없다() {
        givenStoryExists();

        Story otherStory = mock(Story.class);
        StoryComment cursorComment = mock(StoryComment.class);

        when(storyCommentRepository.findById(12L))
                .thenReturn(Optional.of(cursorComment));

        when(cursorComment.getStory()).thenReturn(otherStory);
        when(otherStory.getId()).thenReturn(99L);

        assertThatThrownBy(() ->
                storyService.getComments(USER_ID, STORY_ID, 12L, 20)
        ).isInstanceOf(CustomException.class);
    }

    // 테스트 헬퍼

    private void givenStoryExists() {
        when(storyRepository.existsById(STORY_ID)).thenReturn(true);
    }

    private StoryComment mockComment(
            Long commentId,
            Long authorId,
            String content,
            StoryComment parent
    ) {
        StoryComment comment = mock(StoryComment.class);
        User user = mock(User.class);

        when(comment.getId()).thenReturn(commentId);
        when(comment.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(authorId);
        when(comment.getContent()).thenReturn(content);
        when(comment.getCreatedAt())
                .thenReturn(LocalDateTime.of(2026, 10, 30, 14, 0));
        when(comment.getUpdatedAt())
                .thenReturn(LocalDateTime.of(2026, 10, 30, 14, 0));

        if (parent != null) {
            when(comment.getParentComment()).thenReturn(parent);
        }

        return comment;
    }

    private void givenPets(Long... userIds) {
        List<Pet> pets = java.util.Arrays.stream(userIds)
                .map(id -> {
                    Pet pet = mock(Pet.class);
                    User user = mock(User.class);

                    when(pet.getUser()).thenReturn(user);
                    when(user.getId()).thenReturn(id);
                    when(pet.getName()).thenReturn("반려동물" + id);

                    return pet;
                })
                .toList();

        when(petRepository.findByUserIdIn(anyCollection()))
                .thenReturn(pets);
    }
}
