
package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.notification.service.NotificationService;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.story.dto.StoryCommentCreateRequest;
import com.pettoon.backend.domain.story.dto.StoryCommentCreateResponse;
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
import com.pettoon.backend.domain.notification.entity.NotificationType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoryCommentServiceTest {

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

    @Mock
    private NotificationService notificationService;

    @Mock
    private UserBlockRepository userBlockRepository;

    @InjectMocks
    private StoryService storyService;


    @Test
    void 일반_댓글을_등록한다() {
        // given
        Story story = mock(Story.class);
        User user = mock(User.class);
        User storyAuthor = mock(User.class);
        Pet pet = mock(Pet.class);

        // 스토리 작성자: 2번 사용자
        when(story.getUser()).thenReturn(storyAuthor);
        when(storyAuthor.getId()).thenReturn(2L);

        // 댓글 작성자: 1번 사용자
        when(user.getId()).thenReturn(1L);

        when(storyRepository.findById(14L))
                .thenReturn(Optional.of(story));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(petRepository.findByUserId(1L))
                .thenReturn(Optional.of(pet));

        when(story.getId()).thenReturn(14L);
        when(pet.getName()).thenReturn("콩이");

        StoryComment savedComment = createSavedComment(
                13L, "강아지 너무 귀여워요!"
        );

        when(storyCommentRepository.save(any(StoryComment.class)))
                .thenReturn(savedComment);

        StoryCommentCreateRequest request =
                new StoryCommentCreateRequest(
                        "강아지 너무 귀여워요!",
                        null
                );

        // when
        StoryCommentCreateResponse response =
                storyService.createComment(1L, 14L, request);

        // then
        assertThat(response.commentId()).isEqualTo(13L);
        assertThat(response.storyId()).isEqualTo(14L);
        assertThat(response.parentCommentId()).isNull();
        assertThat(response.userId()).isEqualTo(1L);
        assertThat(response.nickname()).isEqualTo("콩이");
        assertThat(response.content()).isEqualTo("강아지 너무 귀여워요!");
        assertThat(response.isOwner()).isTrue();

        verify(storyCommentRepository).save(any(StoryComment.class));

        // 댓글 알림 생성 검증
        verify(notificationService).createNotification(
                storyAuthor,
                user,
                story,
                NotificationType.COMMENT,
                "강아지 너무 귀여워요!"
        );
    }


    @Test
    void 대댓글을_등록한다() {
        // given
        Story story = mock(Story.class);
        User storyAuthor = mock(User.class);

        when(story.getUser()).thenReturn(storyAuthor);
        when(storyAuthor.getId()).thenReturn(2L);
        User user = mock(User.class);
        Pet pet = mock(Pet.class);
        StoryComment parentComment = mock(StoryComment.class);
        User parentCommentAuthor = mock(User.class);

        when(parentComment.getUser()).thenReturn(parentCommentAuthor);
        when(parentCommentAuthor.getId()).thenReturn(3L);

        when(storyRepository.findById(14L))
                .thenReturn(Optional.of(story));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(petRepository.findByUserId(1L))
                .thenReturn(Optional.of(pet));

        when(story.getId()).thenReturn(14L);
        when(user.getId()).thenReturn(1L);
        when(pet.getName()).thenReturn("콩이");

        when(storyCommentRepository.findById(13L))
                .thenReturn(Optional.of(parentComment));

        when(parentComment.getStory()).thenReturn(story);
        when(parentComment.getId()).thenReturn(13L);

        StoryComment savedComment = createSavedComment(
                14L, "감사합니다!"
        );

        when(storyCommentRepository.save(any(StoryComment.class)))
                .thenReturn(savedComment);

        StoryCommentCreateRequest request =
                new StoryCommentCreateRequest("감사합니다!", 13L);

        // when
        StoryCommentCreateResponse response =
                storyService.createComment(1L, 14L, request);

        // then
        assertThat(response.commentId()).isEqualTo(14L);
        assertThat(response.parentCommentId()).isEqualTo(13L);
        assertThat(response.content()).isEqualTo("감사합니다!");

        verify(storyCommentRepository).save(any(StoryComment.class));
    }

    @Test
    void 반려동물_이름과_프로필_이미지를_반환한다() {
        // given
        Story story = mock(Story.class);
        User storyAuthor = mock(User.class);

        when(story.getUser()).thenReturn(storyAuthor);
        when(storyAuthor.getId()).thenReturn(2L);
        User user = mock(User.class);
        Pet pet = mock(Pet.class);

        when(storyRepository.findById(14L))
                .thenReturn(Optional.of(story));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(petRepository.findByUserId(1L))
                .thenReturn(Optional.of(pet));

        when(story.getId()).thenReturn(14L);
        when(user.getId()).thenReturn(1L);

        when(pet.getName()).thenReturn("콩이");
        when(pet.getProfileImageKey()).thenReturn("pet-profile-key");

        when(storageService.presignGet("pet-profile-key"))
                .thenReturn("https://example.com/pet.jpg");

        StoryComment savedComment = createSavedComment(
                13L, "안녕하세요!"
        );

        when(storyCommentRepository.save(any(StoryComment.class)))
                .thenReturn(savedComment);

        // when
        StoryCommentCreateResponse response =
                storyService.createComment(
                        1L,
                        14L,
                        new StoryCommentCreateRequest("안녕하세요!", null)
                );

        // then
        assertThat(response.nickname()).isEqualTo("콩이");
        assertThat(response.profileImageUrl())
                .isEqualTo("https://example.com/pet.jpg");
    }

    @Test
    void 존재하지_않는_스토리에는_댓글을_등록할_수_없다() {
        when(storyRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                storyService.createComment(
                        1L,
                        999L,
                        new StoryCommentCreateRequest("댓글", null)
                )
        ).isInstanceOf(CustomException.class);

        verify(storyCommentRepository, never())
                .save(any(StoryComment.class));
        verifyNoInteractions(notificationService);
    }

    @Test
    void 존재하지_않는_부모_댓글이면_예외가_발생한다() {
        mockStoryUserPet();

        when(storyCommentRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                storyService.createComment(
                        1L,
                        14L,
                        new StoryCommentCreateRequest("대댓글", 999L)
                )
        ).isInstanceOf(CustomException.class);

        verify(storyCommentRepository, never())
                .save(any(StoryComment.class));
    }

    @Test
    void 다른_스토리의_댓글에는_대댓글을_등록할_수_없다() {
        mockStoryUserPet();

        StoryComment parentComment = mock(StoryComment.class);
        Story otherStory = mock(Story.class);

        when(storyCommentRepository.findById(13L))
                .thenReturn(Optional.of(parentComment));

        when(parentComment.getStory()).thenReturn(otherStory);
        when(otherStory.getId()).thenReturn(99L);

        assertThatThrownBy(() ->
                storyService.createComment(
                        1L,
                        14L,
                        new StoryCommentCreateRequest("대댓글", 13L)
                )
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 대댓글에_다시_답글을_등록할_수_없다() {
        Story story = mockStoryUserPet();

        StoryComment parentComment = mock(StoryComment.class);
        StoryComment grandParent = mock(StoryComment.class);
        User parentCommentAuthor = mock(User.class);

        when(parentComment.getUser()).thenReturn(parentCommentAuthor);
        when(parentCommentAuthor.getId()).thenReturn(3L);

        when(storyCommentRepository.findById(13L))
                .thenReturn(Optional.of(parentComment));

        when(parentComment.getStory()).thenReturn(story);
        when(story.getId()).thenReturn(14L);
        when(parentComment.getParentComment()).thenReturn(grandParent);

        assertThatThrownBy(() ->
                storyService.createComment(
                        1L,
                        14L,
                        new StoryCommentCreateRequest("대댓글", 13L)
                )
        ).isInstanceOf(CustomException.class);
    }

    @Test
    void 빈_댓글과_길이_초과_댓글은_등록할_수_없다() {
        mockStoryUserPet();

        assertThatThrownBy(() ->
                storyService.createComment(
                        1L,
                        14L,
                        new StoryCommentCreateRequest("   ", null)
                )
        ).isInstanceOf(CustomException.class);

        assertThatThrownBy(() ->
                storyService.createComment(
                        1L,
                        14L,
                        new StoryCommentCreateRequest("가".repeat(1001), null)
                )
        ).isInstanceOf(CustomException.class);

        verify(storyCommentRepository, never())
                .save(any(StoryComment.class));
    }

    @Test
    void 반려동물이_등록되지_않으면_댓글을_작성할_수_없다() {
        Story story = mock(Story.class);
        User storyAuthor = mock(User.class);

        when(story.getUser()).thenReturn(storyAuthor);
        when(storyAuthor.getId()).thenReturn(2L);
        User user = mock(User.class);

        when(storyRepository.findById(14L))
                .thenReturn(Optional.of(story));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(petRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                storyService.createComment(
                        1L,
                        14L,
                        new StoryCommentCreateRequest("댓글", null)
                )
        ).isInstanceOf(CustomException.class);
    }

    // ==============================
    // 테스트 헬퍼 메서드
    // ==============================


    private Story mockStoryUserPet() {
        Story story = mock(Story.class);
        User user = mock(User.class);
        User storyAuthor = mock(User.class);
        Pet pet = mock(Pet.class);

        when(storyRepository.findById(14L))
                .thenReturn(Optional.of(story));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(petRepository.findByUserId(1L))
                .thenReturn(Optional.of(pet));

        // 스토리 작성자 정보
        lenient().when(story.getUser()).thenReturn(storyAuthor);
        lenient().when(storyAuthor.getId()).thenReturn(2L);

        return story;
    }


    private StoryComment createSavedComment(
            Long commentId,
            String content
    ) {
        StoryComment comment = mock(StoryComment.class);

        when(comment.getId()).thenReturn(commentId);
        when(comment.getContent()).thenReturn(content);

        LocalDateTime now = LocalDateTime.of(2026, 10, 30, 21, 0);

        when(comment.getCreatedAt()).thenReturn(now);
        when(comment.getUpdatedAt()).thenReturn(now);

        return comment;
    }
}
