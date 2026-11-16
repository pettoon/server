package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.dto.RevisionChoice;
import com.pettoon.backend.domain.webtoon.dto.RevisionSelectResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.image.ImageThumbnailService;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevisionSelectServiceTest {

    private static final Long USER_ID = 1L;
    private static final List<String> OLD_FILES = List.of("old/merged.png", "old/c1.png", "old/c2.png", "old/c3.png");
    private static final List<String> NEW_FILES = List.of("new/merged.png", "new/c1.png", "new/c2.png", "new/c3.png");

    @Mock private WebtoonGenerationRepository generationRepository;
    @Mock private WebtoonRepository webtoonRepository;
    @Mock private WebtoonService webtoonService;
    @Mock private AfterCommitStorageCleaner storageCleaner;
    @Mock private ImageThumbnailService thumbnailService;

    private RevisionSelectService service;
    private User user;
    private WebtoonGeneration parent;
    private WebtoonGeneration revision;

    @BeforeEach
    void setUp() {
        service = new RevisionSelectService(generationRepository, webtoonRepository, webtoonService, storageCleaner,
                thumbnailService);
        user = mock(User.class);
        parent = WebtoonGeneration.create(user, mock(Pet.class), "산책", "LINE_ART", List.of("s1", "s2", "s3"),
                LocalDate.of(2026, 10, 28), LocalDateTime.of(2026, 10, 28, 13, 0));
        ReflectionTestUtils.setField(parent, "id", 6L);
        parent.markSucceeded(OLD_FILES.get(0), OLD_FILES.subList(1, 4));
        revision = WebtoonGeneration.createRevision(parent, 2, "창밖", LocalDateTime.of(2026, 10, 28, 14, 0));
        ReflectionTestUtils.setField(revision, "id", 55L);
        revision.markSucceeded(NEW_FILES.get(0), NEW_FILES.subList(1, 4));

        lenient().when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(user));
        lenient().when(generationRepository.findByIdAndUserIdForUpdate(55L, USER_ID)).thenReturn(Optional.of(revision));
        lenient().when(generationRepository.findByIdForUpdate(6L)).thenReturn(Optional.of(parent));
        lenient().when(webtoonRepository.findByGeneration_Id(6L)).thenReturn(Optional.empty());
    }

    @SuppressWarnings("unchecked")
    private Collection<String> deletedFiles(int times) {
        ArgumentCaptor<Collection<String>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(storageCleaner, org.mockito.Mockito.times(times)).deleteAfterCommit(captor.capture());
        return captor.getValue();
    }

    @Test
    void 저장_전에_수정_후를_고르면_부모의_결과를_수정본으로_바꾸고_옛_파일을_지운다() {
        RevisionSelectResponse response = service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(response.generationId()).isEqualTo(6L);
        assertThat(response.use()).isEqualTo(RevisionChoice.AFTER);
        assertThat(response.webtoon()).as("저장 전이라 만화가 없다").isNull();
        assertThat(parent.getResultImageUrl()).isEqualTo("new/merged.png");
        assertThat(parent.getResultCutImageUrls()).containsExactly("new/c1.png", "new/c2.png", "new/c3.png");
        assertThat(deletedFiles(1)).containsExactlyInAnyOrderElementsOf(OLD_FILES);
        assertThat(revision.getResultImageUrl()).as("수정본 행은 같은 파일을 그대로 가리킨다").isEqualTo("new/merged.png");
    }

    /** 새 사진을 올려 고친 수정 건(2번 컷)으로 바꿔 끼운다. */
    private WebtoonGeneration useRevisionWithNewPhoto() {
        WebtoonGeneration withPhoto = WebtoonGeneration.createRevision(parent, 2, "창밖",
                LocalDateTime.of(2026, 10, 28, 14, 0), "new-photo");
        ReflectionTestUtils.setField(withPhoto, "id", 55L);
        withPhoto.markSucceeded(NEW_FILES.get(0), NEW_FILES.subList(1, 4));
        when(generationRepository.findByIdAndUserIdForUpdate(55L, USER_ID)).thenReturn(Optional.of(withPhoto));
        return withPhoto;
    }

    @Test
    void 새_사진으로_고친_수정에서_수정_후를_고르면_그_컷의_원본_사진을_새_사진으로_바꾸고_옛_사진을_지운다() {
        WebtoonGeneration withPhoto = useRevisionWithNewPhoto();

        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(parent.getSourceImageUrls()).containsExactly("s1", "new-photo", "s3");
        assertThat(withPhoto.getSourceImageUrls()).as("새 사진의 주인은 부모로 넘어간다").isEmpty();
        assertThat(deletedFiles(1)).containsExactlyInAnyOrder(
                "old/merged.png", "old/c1.png", "old/c2.png", "old/c3.png", "s2");
    }

    @Test
    void 새_사진으로_고친_수정에서_수정_후를_다시_보내도_원본_사진을_다시_바꾸지_않는다() {
        useRevisionWithNewPhoto();
        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(parent.getSourceImageUrls()).containsExactly("s1", "new-photo", "s3");
        verify(storageCleaner, org.mockito.Mockito.times(1)).deleteAfterCommit(anyCollection());
    }

    @Test
    void 새_사진으로_고친_수정에서_수정_전을_고르면_새_사진도_지우고_원본_사진은_그대로_둔다() {
        WebtoonGeneration withPhoto = useRevisionWithNewPhoto();

        service.select(USER_ID, 55L, RevisionChoice.BEFORE);

        assertThat(parent.getSourceImageUrls()).containsExactly("s1", "s2", "s3");
        assertThat(deletedFiles(1)).containsExactlyInAnyOrder(
                "new/merged.png", "new/c1.png", "new/c2.png", "new/c3.png", "new-photo");
        assertThat(withPhoto.getSourceImageUrls()).isEmpty();
    }

    @Test
    void 저장된_만화면_만화_이미지도_바꾸고_갱신된_상세를_돌려준다() {
        Webtoon webtoon = Webtoon.create(parent, user, OLD_FILES.get(0), "글", List.of(), LocalDate.of(2026, 10, 28));
        ReflectionTestUtils.setField(webtoon, "id", 31L);
        when(webtoonRepository.findByGeneration_Id(6L)).thenReturn(Optional.of(webtoon));
        WebtoonDetailResponse detail = mock(WebtoonDetailResponse.class);
        when(webtoonService.getDetail(USER_ID, 31L)).thenReturn(detail);

        RevisionSelectResponse response = service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(webtoon.getImageUrl()).isEqualTo("new/merged.png");
        assertThat(response.webtoon()).isSameAs(detail);
    }

    @Test
    void 저장된_만화의_이미지를_바꾸면_새_이미지의_축소본으로_바꾼다() {
        Webtoon webtoon = Webtoon.create(parent, user, OLD_FILES.get(0), "글", List.of(), LocalDate.of(2026, 10, 28));
        webtoon.updateThumbnail("old/merged-thumb.jpg");
        ReflectionTestUtils.setField(webtoon, "id", 31L);
        when(webtoonRepository.findByGeneration_Id(6L)).thenReturn(Optional.of(webtoon));
        when(thumbnailService.createWebtoonThumbnail("new/merged.png")).thenReturn("new/merged-thumb.jpg");
        when(webtoonService.getDetail(USER_ID, 31L)).thenReturn(mock(WebtoonDetailResponse.class));

        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(webtoon.getThumbnailKey()).isEqualTo("new/merged-thumb.jpg");
    }

    @Test
    void 저장된_만화의_이미지를_바꾸면_이전_이미지의_축소본은_커밋_뒤에_지운다() {
        Webtoon webtoon = Webtoon.create(parent, user, OLD_FILES.get(0), "글", List.of(), LocalDate.of(2026, 10, 28));
        webtoon.updateThumbnail("old/merged-thumb.jpg");
        ReflectionTestUtils.setField(webtoon, "id", 31L);
        when(webtoonRepository.findByGeneration_Id(6L)).thenReturn(Optional.of(webtoon));
        when(thumbnailService.createWebtoonThumbnail("new/merged.png")).thenReturn("new/merged-thumb.jpg");
        when(webtoonService.getDetail(USER_ID, 31L)).thenReturn(mock(WebtoonDetailResponse.class));

        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        Collection<String> deleted = deletedFiles(1);
        assertThat(deleted).contains("old/merged-thumb.jpg");
        // 새 이미지와 새 축소본은 지우지 않는다
        assertThat(deleted).doesNotContain("new/merged.png", "new/merged-thumb.jpg");
    }

    @Test
    void 저장된_만화의_축소본_키가_비어_있어도_규칙으로_만든_이전_축소본을_지운다() {
        Webtoon webtoon = Webtoon.create(parent, user, OLD_FILES.get(0), "글", List.of(), LocalDate.of(2026, 10, 28));
        ReflectionTestUtils.setField(webtoon, "id", 31L);
        when(webtoonRepository.findByGeneration_Id(6L)).thenReturn(Optional.of(webtoon));
        when(thumbnailService.createWebtoonThumbnail("new/merged.png")).thenReturn("new/merged-thumb.jpg");
        when(webtoonService.getDetail(USER_ID, 31L)).thenReturn(mock(WebtoonDetailResponse.class));

        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(deletedFiles(1)).contains("old/merged-thumb.jpg");
    }

    @Test
    void 저장_전인_생성_건에서_수정_후를_고르면_축소본을_만들거나_지우지_않는다() {
        // 저장된 만화가 없으면 축소본도 없다 (setUp의 기본 스텁: findByGeneration_Id → empty)
        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        org.mockito.Mockito.verifyNoInteractions(thumbnailService);
        assertThat(deletedFiles(1)).noneMatch(key -> key.endsWith("-thumb.jpg"));
    }

    @Test
    void 새_축소본을_만들지_못하면_이전_축소본_키를_남기지_않는다() {
        Webtoon webtoon = Webtoon.create(parent, user, OLD_FILES.get(0), "글", List.of(), LocalDate.of(2026, 10, 28));
        webtoon.updateThumbnail("old/merged-thumb.jpg");
        ReflectionTestUtils.setField(webtoon, "id", 31L);
        when(webtoonRepository.findByGeneration_Id(6L)).thenReturn(Optional.of(webtoon));
        when(thumbnailService.createWebtoonThumbnail("new/merged.png")).thenReturn(null);
        when(webtoonService.getDetail(USER_ID, 31L)).thenReturn(mock(WebtoonDetailResponse.class));

        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(webtoon.getThumbnailKey()).isNull();
    }

    @Test
    void 수정_후를_다시_보내면_그대로_성공하고_파일을_다시_지우지_않는다() {
        service.select(USER_ID, 55L, RevisionChoice.AFTER);

        RevisionSelectResponse again = service.select(USER_ID, 55L, RevisionChoice.AFTER);

        assertThat(again.use()).isEqualTo(RevisionChoice.AFTER);
        verify(storageCleaner, org.mockito.Mockito.times(1)).deleteAfterCommit(anyCollection());
    }

    @Test
    void 수정_전을_고르면_부모는_그대로이고_수정본_파일을_지우고_비운다() {
        RevisionSelectResponse response = service.select(USER_ID, 55L, RevisionChoice.BEFORE);

        assertThat(response.use()).isEqualTo(RevisionChoice.BEFORE);
        assertThat(parent.getResultImageUrl()).isEqualTo("old/merged.png");
        assertThat(deletedFiles(1)).containsExactlyInAnyOrderElementsOf(NEW_FILES);
        assertThat(revision.getResultImageUrl()).isNull();
        assertThat(revision.getResultCutImageUrls()).isNull();
        assertThat(revision.getStatus()).isEqualTo("SUCCEEDED");
    }

    @Test
    void 수정_전을_다시_보내면_그대로_성공한다() {
        service.select(USER_ID, 55L, RevisionChoice.BEFORE);

        assertThat(service.select(USER_ID, 55L, RevisionChoice.BEFORE).use()).isEqualTo(RevisionChoice.BEFORE);
        verify(storageCleaner, org.mockito.Mockito.times(1)).deleteAfterCommit(anyCollection());
    }

    @Test
    void 한_번_정한_뒤_반대로_고르면_409이다() {
        service.select(USER_ID, 55L, RevisionChoice.AFTER);
        assertThatThrownBy(() -> service.select(USER_ID, 55L, RevisionChoice.BEFORE))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.REVISION_ALREADY_SELECTED));
        assertThat(parent.getResultImageUrl()).isEqualTo("new/merged.png");
    }

    @Test
    void 수정_전을_고른_뒤_수정_후를_고르면_409이다() {
        service.select(USER_ID, 55L, RevisionChoice.BEFORE);

        assertThatThrownBy(() -> service.select(USER_ID, 55L, RevisionChoice.AFTER))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.REVISION_ALREADY_SELECTED));
        assertThat(parent.getResultImageUrl()).isEqualTo("old/merged.png");
    }

    @Test
    void 수정이_끝나지_않았거나_실패한_건은_고를_수_없다() {
        WebtoonGeneration processing = WebtoonGeneration.createRevision(parent, 2, "x",
                LocalDateTime.of(2026, 10, 28, 14, 0));
        WebtoonGeneration failed = WebtoonGeneration.createRevision(parent, 2, "x",
                LocalDateTime.of(2026, 10, 28, 14, 0));
        failed.markFailed("실패");
        when(generationRepository.findByIdAndUserIdForUpdate(55L, USER_ID))
                .thenReturn(Optional.of(processing), Optional.of(failed));

        for (RevisionChoice use : List.of(RevisionChoice.AFTER, RevisionChoice.BEFORE)) {
            assertThatThrownBy(() -> service.select(USER_ID, 55L, use))
                    .isInstanceOfSatisfying(CustomException.class, e ->
                            assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.GENERATION_NOT_READY));
        }
        verify(storageCleaner, never()).deleteAfterCommit(anyCollection());
    }

    @Test
    void 내_수정_건이_아니거나_수정_건이_아닌_생성_건이면_404이다() {
        when(generationRepository.findByIdAndUserIdForUpdate(55L, 2L)).thenReturn(Optional.empty());
        when(generationRepository.findUserForUpdate(2L)).thenReturn(Optional.of(user));
        when(generationRepository.findByIdAndUserIdForUpdate(6L, USER_ID)).thenReturn(Optional.of(parent));

        assertThatThrownBy(() -> service.select(2L, 55L, RevisionChoice.AFTER))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.GENERATION_NOT_FOUND));
        assertThatThrownBy(() -> service.select(USER_ID, 6L, RevisionChoice.AFTER))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.GENERATION_NOT_FOUND));
    }
}
