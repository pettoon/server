package com.pettoon.backend.domain.story.service;

import com.pettoon.backend.domain.file.dto.FilePurpose;
import com.pettoon.backend.domain.file.service.FileService;
import com.pettoon.backend.domain.story.dto.StoryBulkDeleteResponse;
import com.pettoon.backend.domain.story.dto.StoryCreateRequest;
import com.pettoon.backend.domain.story.dto.StoryCreateResponse;
import com.pettoon.backend.domain.story.dto.StoryDetailResponse;
import com.pettoon.backend.domain.story.dto.StoryUpdateRequest;
import com.pettoon.backend.domain.story.dto.StoryUpdateResponse;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.dto.UserStoryListResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoryManageServiceTest {

    private static final Long USER_ID = 1L;
    private static final String KEY_A = "dev/story-original/1/aaaaaaaa-0000-4000-8000-000000000001.jpg";
    private static final String KEY_B = "dev/story-original/1/bbbbbbbb-0000-4000-8000-000000000002.jpg";

    @Mock private StoryRepository storyRepository;
    @Mock private WebtoonRepository webtoonRepository;
    @Mock private FileService fileService;
    @Mock private StorageService storageService;
    @Mock private StoryDeletionService storyDeletionService;
    @Mock private AfterCommitStorageCleaner storageCleaner;

    private StoryManageService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new StoryManageService(storyRepository, webtoonRepository, fileService, storageService,
                storyDeletionService, storageCleaner);
        user = mock(User.class);
    }

    private Webtoon webtoon(long id, String imageKey) {
        Webtoon webtoon = Webtoon.create(mock(WebtoonGeneration.class), user, imageKey, "글", List.of(),
                LocalDate.of(2026, 10, 28));
        ReflectionTestUtils.setField(webtoon, "id", id);
        return webtoon;
    }

    private Story story(long id, Webtoon webtoon, List<String> keys, String content, String visibility) {
        Story story = Story.create(user, webtoon, keys, content, visibility);
        ReflectionTestUtils.setField(story, "id", id);
        ReflectionTestUtils.setField(story, "createdAt", LocalDateTime.of(2026, 10, 28, 14, 30, 0));
        ReflectionTestUtils.setField(story, "updatedAt", LocalDateTime.of(2026, 10, 28, 15, 0, 0));
        return story;
    }

    private static void assertCode(Runnable action, CustomErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CustomException.class, e ->
                assertThat(e.getCustomErrorCode()).isEqualTo(code));
    }

    private void stubMyStory(Story story) {
        when(storyRepository.findByIdAndUser_Id(story.getId(), USER_ID)).thenReturn(Optional.of(story));
    }

    // ---------- 작성 ----------

    @Test
    void 스토리를_작성하면_공개_범위는_기본_PUBLIC이고_내용은_다듬어_저장한다() {
        Webtoon webtoon = webtoon(12L, "dev/w/m.png");
        when(webtoonRepository.findByIdAndUser_Id(12L, USER_ID)).thenReturn(Optional.of(webtoon));
        when(storageService.exists(KEY_A)).thenReturn(true);
        when(storageService.presignGet("dev/w/m.png")).thenReturn("https://signed/m");
        when(storyRepository.save(any(Story.class))).thenAnswer(invocation -> {
            Story saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 25L);
            ReflectionTestUtils.setField(saved, "createdAt", LocalDateTime.of(2026, 10, 28, 14, 30, 0));
            return saved;
        });

        StoryCreateResponse response = service.create(USER_ID,
                new StoryCreateRequest(12L, List.of(KEY_A), "  공원에서 놀았어요  ", null));

        assertThat(response.storyId()).isEqualTo(25L);
        assertThat(response.webtoonId()).isEqualTo(12L);
        assertThat(response.imageUrl()).isEqualTo("https://signed/m");
        assertThat(response.visibility()).isEqualTo("PUBLIC");
        assertThat(response.createdAt()).as("초가 0이어도 초까지 표시").isEqualTo("2026-10-28T14:30:00");
        ArgumentCaptor<Story> saved = ArgumentCaptor.forClass(Story.class);
        verify(storyRepository).save(saved.capture());
        assertThat(saved.getValue().getContent()).isEqualTo("공원에서 놀았어요");
        assertThat(saved.getValue().getSourceImageUrls()).containsExactly(KEY_A);
        assertThat(saved.getValue().getUser()).isSameAs(user);
        verify(fileService).requireOwnedKey(USER_ID, FilePurpose.STORY_ORIGINAL, KEY_A);
    }

    @Test
    void 원본_사진과_내용은_없어도_되고_빈_내용은_null로_저장한다() {
        when(webtoonRepository.findByIdAndUser_Id(12L, USER_ID)).thenReturn(Optional.of(webtoon(12L, "k")));
        when(storyRepository.save(any(Story.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(USER_ID, new StoryCreateRequest(12L, null, "   ", "FRIENDS"));

        ArgumentCaptor<Story> saved = ArgumentCaptor.forClass(Story.class);
        verify(storyRepository).save(saved.capture());
        assertThat(saved.getValue().getContent()).isNull();
        assertThat(saved.getValue().getSourceImageUrls()).isEmpty();
        assertThat(saved.getValue().getVisibility()).isEqualTo("FRIENDS");
        verifyNoInteractions(fileService);
    }

    @Test
    void 내_웹툰이_아니면_404이다() {
        when(webtoonRepository.findByIdAndUser_Id(12L, USER_ID)).thenReturn(Optional.empty());

        assertCode(() -> service.create(USER_ID, new StoryCreateRequest(12L, null, "글", "PUBLIC")),
                CustomErrorCode.WEBTOON_NOT_FOUND);
    }

    @Test
    void 공개_범위가_PUBLIC_FRIENDS가_아니면_400이다() {
        when(webtoonRepository.findByIdAndUser_Id(12L, USER_ID)).thenReturn(Optional.of(webtoon(12L, "k")));

        assertCode(() -> service.create(USER_ID, new StoryCreateRequest(12L, null, "글", "PRIVATE")),
                CustomErrorCode.INVALID_INPUT);
        verify(storyRepository, never()).save(any());
    }

    @Test
    void 원본_사진_키가_잘못되었거나_올리지_않았거나_중복이면_저장하지_않는다() {
        when(webtoonRepository.findByIdAndUser_Id(12L, USER_ID)).thenReturn(Optional.of(webtoon(12L, "k")));
        doThrow(new CustomException(CustomErrorCode.INVALID_FILE_KEY))
                .when(fileService).requireOwnedKey(USER_ID, FilePurpose.STORY_ORIGINAL, "dev/story-original/2/x.jpg");

        assertCode(() -> service.create(USER_ID, new StoryCreateRequest(12L, List.of("dev/story-original/2/x.jpg"), "글", null)),
                CustomErrorCode.INVALID_FILE_KEY);

        when(storageService.exists(KEY_A)).thenReturn(false);
        assertCode(() -> service.create(USER_ID, new StoryCreateRequest(12L, List.of(KEY_A), "글", null)),
                CustomErrorCode.INVALID_FILE_KEY);

        assertCode(() -> service.create(USER_ID, new StoryCreateRequest(12L, List.of(KEY_A, KEY_A), "글", null)),
                CustomErrorCode.INVALID_INPUT);
        verify(storyRepository, never()).save(any());
    }

    // ---------- 내 스토리 목록 ----------

    @Test
    void 목록은_최신순으로_size만큼_주고_더_있으면_다음_커서를_준다() {
        Webtoon w = webtoon(1L, "dev/w/1.png");
        List<Story> found = List.of(story(30, w, List.of(), "a", "PUBLIC"), story(29, w, List.of(), "b", "FRIENDS"),
                story(28, w, List.of(), "c", "PUBLIC"));
        when(storyRepository.findByUser_IdOrderByIdDesc(org.mockito.ArgumentMatchers.eq(USER_ID), any(Pageable.class)))
                .thenReturn(found);
        when(storyRepository.countByUser_Id(USER_ID)).thenReturn(16L);
        when(storageService.presignGet("dev/w/1.png")).thenReturn("https://signed/1");

        UserStoryListResponse response = service.getMyStories(USER_ID, null, null, 2);

        assertThat(response.stories()).extracting("storyId").containsExactly(30L, 29L);
        assertThat(response.stories().get(1).visibility()).isEqualTo("FRIENDS");
        assertThat(response.stories().get(0).imageUrl()).isEqualTo("https://signed/1");
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isEqualTo(29L);
        assertThat(response.totalCount()).isEqualTo(16L);
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(storyRepository).findByUser_IdOrderByIdDesc(org.mockito.ArgumentMatchers.eq(USER_ID), page.capture());
        assertThat(page.getValue().getPageSize()).as("다음 페이지 확인용으로 하나 더 읽음").isEqualTo(3);
    }

    @Test
    void 마지막_페이지는_hasNext가_false이고_커서가_있으면_커서_뒤를_읽는다() {
        Webtoon w = webtoon(1L, "dev/w/1.png");
        when(storyRepository.findByUser_IdAndIdLessThanOrderByIdDesc(
                org.mockito.ArgumentMatchers.eq(USER_ID), org.mockito.ArgumentMatchers.eq(29L), any(Pageable.class)))
                .thenReturn(List.of(story(28, w, List.of(), "c", "PUBLIC")));
        when(storyRepository.countByUser_Id(USER_ID)).thenReturn(16L);

        UserStoryListResponse response = service.getMyStories(USER_ID, "LATEST", 29L, null);

        assertThat(response.stories()).hasSize(1);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
    }

    @Test
    void size가_범위를_벗어나거나_모르는_정렬이면_400이다() {
        for (int size : new int[] {0, 51, -1}) {
            assertCode(() -> service.getMyStories(USER_ID, null, null, size), CustomErrorCode.INVALID_INPUT);
        }
        assertCode(() -> service.getMyStories(USER_ID, "OLDEST", null, 10), CustomErrorCode.INVALID_INPUT);
        verifyNoInteractions(storyRepository);
    }

    // ---------- 상세 ----------

    @Test
    void 상세는_웹툰과_원본_사진과_공개_범위를_돌려준다() {
        Story story = story(25, webtoon(12L, "dev/w/m.png"), List.of(KEY_A, KEY_B), "내용", "FRIENDS");
        stubMyStory(story);
        when(storageService.presignGet("dev/w/m.png")).thenReturn("https://signed/m");
        when(storageService.presignGet(KEY_A)).thenReturn("https://signed/a");
        when(storageService.presignGet(KEY_B)).thenReturn("https://signed/b");

        StoryDetailResponse response = service.getDetail(USER_ID, 25L);

        assertThat(response.webtoonId()).isEqualTo(12L);
        assertThat(response.imageUrl()).isEqualTo("https://signed/m");
        assertThat(response.originalImageUrls()).containsExactly("https://signed/a", "https://signed/b");
        assertThat(response.content()).isEqualTo("내용");
        assertThat(response.visibility()).isEqualTo("FRIENDS");
        assertThat(response.createdAt()).isEqualTo("2026-10-28T14:30:00");
        assertThat(response.updatedAt()).isEqualTo("2026-10-28T15:00:00");
    }

    @Test
    void 내_스토리가_아니면_상세도_404이다() {
        when(storyRepository.findByIdAndUser_Id(25L, 2L)).thenReturn(Optional.empty());

        assertCode(() -> service.getDetail(2L, 25L), CustomErrorCode.STORY_NOT_FOUND);
    }

    // ---------- 수정 ----------

    @Test
    void 보내지_않은_항목은_바꾸지_않는다() {
        Story story = story(25, webtoon(12L, "dev/w/m.png"), List.of(KEY_A), "원래", "PUBLIC");
        stubMyStory(story);
        when(storyRepository.saveAndFlush(story)).thenReturn(story);

        StoryUpdateResponse response = service.update(USER_ID, 25L, new StoryUpdateRequest(null, null, null, "FRIENDS"));

        assertThat(response.visibility()).isEqualTo("FRIENDS");
        assertThat(story.getContent()).isEqualTo("원래");
        assertThat(story.getSourceImageUrls()).containsExactly(KEY_A);
        assertThat(story.getWebtoon().getId()).isEqualTo(12L);
        verify(storageCleaner, never()).deleteAfterCommit(anyCollection());
    }

    @Test
    void 원본_사진_목록을_바꾸면_빠진_사진_파일은_커밋_뒤에_지운다() {
        Story story = story(25, webtoon(12L, "dev/w/m.png"), List.of(KEY_A, KEY_B), "원래", "PUBLIC");
        stubMyStory(story);
        when(storageService.exists(KEY_B)).thenReturn(true);
        when(storyRepository.saveAndFlush(story)).thenReturn(story);

        service.update(USER_ID, 25L, new StoryUpdateRequest(null, List.of(KEY_B), null, null));

        assertThat(story.getSourceImageUrls()).containsExactly(KEY_B);
        ArgumentCaptor<Collection<String>> removed = ArgumentCaptor.forClass(Collection.class);
        verify(storageCleaner).deleteAfterCommit(removed.capture());
        assertThat(removed.getValue()).containsExactly(KEY_A);
    }

    @Test
    void 빈_목록이면_원본_사진을_모두_지우고_빈_내용은_내용을_지운다() {
        Story story = story(25, webtoon(12L, "dev/w/m.png"), List.of(KEY_A), "원래", "PUBLIC");
        stubMyStory(story);
        when(storyRepository.saveAndFlush(story)).thenReturn(story);

        service.update(USER_ID, 25L, new StoryUpdateRequest(null, List.of(), "  ", null));

        assertThat(story.getSourceImageUrls()).isEmpty();
        assertThat(story.getContent()).isNull();
        ArgumentCaptor<Collection<String>> removed = ArgumentCaptor.forClass(Collection.class);
        verify(storageCleaner).deleteAfterCommit(removed.capture());
        assertThat(removed.getValue()).containsExactly(KEY_A);
    }

    @Test
    void 웹툰을_바꿀_수_있고_내_웹툰이_아니면_404이다() {
        Story story = story(25, webtoon(12L, "dev/w/m.png"), List.of(), "글", "PUBLIC");
        stubMyStory(story);
        when(webtoonRepository.findByIdAndUser_Id(15L, USER_ID)).thenReturn(Optional.of(webtoon(15L, "dev/w/n.png")));
        when(webtoonRepository.findByIdAndUser_Id(99L, USER_ID)).thenReturn(Optional.empty());
        when(storyRepository.saveAndFlush(story)).thenReturn(story);

        StoryUpdateResponse response = service.update(USER_ID, 25L, new StoryUpdateRequest(15L, null, null, null));
        assertThat(response.webtoonId()).isEqualTo(15L);

        assertCode(() -> service.update(USER_ID, 25L, new StoryUpdateRequest(99L, null, null, null)),
                CustomErrorCode.WEBTOON_NOT_FOUND);
    }

    @Test
    void 수정할_때도_공개_범위_검사와_내_스토리_검사를_한다() {
        Story story = story(25, webtoon(12L, "k"), List.of(), "글", "PUBLIC");
        stubMyStory(story);
        when(storyRepository.findByIdAndUser_Id(26L, USER_ID)).thenReturn(Optional.empty());

        assertCode(() -> service.update(USER_ID, 25L, new StoryUpdateRequest(null, null, null, "SECRET")),
                CustomErrorCode.INVALID_INPUT);
        assertCode(() -> service.update(USER_ID, 26L, new StoryUpdateRequest(null, null, "x", null)),
                CustomErrorCode.STORY_NOT_FOUND);
    }

    // ---------- 삭제 ----------

    @Test
    void 삭제는_공용_스토리_삭제_서비스로_지운다() {
        Story story = story(25, webtoon(12L, "k"), List.of(KEY_A), "글", "PUBLIC");
        stubMyStory(story);

        service.delete(USER_ID, 25L);

        verify(storyDeletionService).deleteStories(List.of(story));
    }

    @Test
    void 내_스토리가_아니면_삭제도_404이고_아무것도_지우지_않는다() {
        when(storyRepository.findByIdAndUser_Id(25L, 2L)).thenReturn(Optional.empty());

        assertCode(() -> service.delete(2L, 25L), CustomErrorCode.STORY_NOT_FOUND);
        verifyNoInteractions(storyDeletionService);
    }

    @Test
    void 여러_개를_한꺼번에_지우고_중복_ID는_하나로_센다() {
        Webtoon w = webtoon(12L, "k");
        List<Story> mine = List.of(story(1, w, List.of(), "a", "PUBLIC"), story(2, w, List.of(), "b", "PUBLIC"));
        when(storyRepository.findByIdInAndUser_Id(anyCollection(), org.mockito.ArgumentMatchers.eq(USER_ID)))
                .thenReturn(mine);
        when(storyDeletionService.deleteStories(mine)).thenReturn(2);

        StoryBulkDeleteResponse response = service.deleteMany(USER_ID, List.of(1L, 2L, 2L));

        assertThat(response.deletedCount()).isEqualTo(2);
    }

    @Test
    void 하나라도_내_스토리가_아니면_아무것도_지우지_않고_404이다() {
        Webtoon w = webtoon(12L, "k");
        when(storyRepository.findByIdInAndUser_Id(anyCollection(), org.mockito.ArgumentMatchers.eq(USER_ID)))
                .thenReturn(List.of(story(1, w, List.of(), "a", "PUBLIC")));

        assertCode(() -> service.deleteMany(USER_ID, List.of(1L, 2L)), CustomErrorCode.STORY_NOT_FOUND);
        verifyNoInteractions(storyDeletionService);
    }
}
