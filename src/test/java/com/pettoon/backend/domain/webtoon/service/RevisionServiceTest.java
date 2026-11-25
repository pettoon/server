package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.dto.GenerationCreateResponse;
import com.pettoon.backend.domain.webtoon.dto.RevisionCreateRequest;
import com.pettoon.backend.domain.webtoon.dto.RevisionType;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevisionServiceTest {

    private static final Long USER_ID = 1L;
    private static final String MERGED = "dev/webtoon-result/1/6/merged.png";
    private static final List<String> CUTS = List.of(
            "dev/webtoon-result/1/6/cut-1.png", "dev/webtoon-result/1/6/cut-2.png", "dev/webtoon-result/1/6/cut-3.png");
    private static final List<String> SOURCES = List.of(
            "dev/webtoon-source/1/a.jpg", "dev/webtoon-source/1/b.jpg", "dev/webtoon-source/1/c.jpg");

    @Mock private WebtoonGenerationRepository generationRepository;
    @Mock private GenerationQuotaService quotaService;
    @Mock private GenerationGuard guard;
    @Mock private StorageService storageService;
    @Mock private GenerationJobRunner jobRunner;
    @Mock private PromptGuard promptGuard;
    @Mock private ReplacementPhotoChecker photoChecker;
    @Mock private PlatformTransactionManager transactionManager;

    private RevisionService service;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        // 2026-10-28 14:30 KST
        Clock clock = Clock.fixed(Instant.parse("2026-10-28T05:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new RevisionService(generationRepository, quotaService,
                new GenerationQuotaProperties(2, 20, 10000, 25, 10), guard, storageService, jobRunner, promptGuard,
                photoChecker, clock, transactionManager);
    }

    private WebtoonGeneration succeededParent() {
        WebtoonGeneration parent = WebtoonGeneration.create(mock(User.class), mock(Pet.class), "산책", "LINE_ART",
                SOURCES, LocalDate.of(2026, 10, 28), LocalDateTime.of(2026, 10, 28, 13, 0));
        ReflectionTestUtils.setField(parent, "id", 6L);
        parent.markSucceeded(MERGED, CUTS);
        return parent;
    }

    private static RevisionCreateRequest request(RevisionType type, int cutIndex) {
        return new RevisionCreateRequest(type, cutIndex, " 창밖을 보고 있어요 ", null);
    }

    private static RevisionCreateRequest requestWithPhoto(RevisionType type, int cutIndex, String sourceImageKey) {
        return new RevisionCreateRequest(type, cutIndex, " 창밖을 보고 있어요 ", sourceImageKey);
    }

    private void stubFilesExist() {
        when(storageService.exists(any())).thenReturn(true);
    }

    private void stubReserve(WebtoonGeneration parent, long usedThisMonth, long usedToday) {
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(mock(User.class)));
        when(generationRepository.existsByParent_IdAndKind(6L, "REVISION")).thenReturn(false);
        when(quotaService.usedThisMonth(USER_ID)).thenReturn(usedThisMonth);
        when(quotaService.usedToday(USER_ID)).thenReturn(usedToday);
        when(generationRepository.findById(6L)).thenReturn(Optional.of(parent));
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            WebtoonGeneration saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 55L);
            return saved;
        });
    }

    private static void assertCode(Runnable action, CustomErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CustomException.class, e ->
                assertThat(e.getCustomErrorCode()).isEqualTo(code));
    }

    @Test
    void 수정_설명이_부적절하면_수정_건을_저장하지_않고_거절한다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        doThrow(new CustomException(CustomErrorCode.INAPPROPRIATE_PROMPT))
                .when(promptGuard).check(USER_ID, "창밖을 보고 있어요");

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.COMPLETED_RESULT, 1)),
                CustomErrorCode.INAPPROPRIATE_PROMPT);

        verify(generationRepository, never()).findUserForUpdate(any());
        verify(generationRepository, never()).save(any());
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 원본_이미지_변경_수정은_그_컷의_원본_사진과_함께_작업을_예약하고_수정_건을_저장한다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        stubReserve(parent, 5, 0);

        GenerationCreateResponse response = service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 2));

        assertThat(response.generationId()).isEqualTo(55L);
        assertThat(response.status()).isEqualTo("PROCESSING");
        assertThat(response.remainingToday()).isEqualTo(1);
        assertThat(response.remainingThisMonth()).isEqualTo(14);

        ArgumentCaptor<WebtoonGeneration> saved = ArgumentCaptor.forClass(WebtoonGeneration.class);
        verify(generationRepository).save(saved.capture());
        WebtoonGeneration revision = saved.getValue();
        assertThat(revision.getKind()).isEqualTo("REVISION");
        assertThat(revision.getParent()).isSameAs(parent);
        assertThat(revision.getTargetCut()).isEqualTo(2);
        assertThat(revision.getPrompt()).isEqualTo("창밖을 보고 있어요");
        assertThat(revision.getStatus()).isEqualTo("PROCESSING");
        assertThat(revision.getAiRequestedAt()).isEqualTo(LocalDateTime.of(2026, 10, 28, 14, 30));
        assertThat(revision.getRecordDate()).isEqualTo(LocalDate.of(2026, 10, 28));

        ArgumentCaptor<GenerationJobRunner.RevisionJob> job = ArgumentCaptor.forClass(GenerationJobRunner.RevisionJob.class);
        verify(jobRunner).submitRevision(job.capture());
        assertThat(job.getValue().generationId()).isEqualTo(55L);
        assertThat(job.getValue().parentMergedKey()).isEqualTo(MERGED);
        assertThat(job.getValue().parentCutKeys()).isEqualTo(CUTS);
        assertThat(job.getValue().sourceKey()).isEqualTo(SOURCES.get(1));
        assertThat(job.getValue().cutIndex()).isEqualTo(2);
        assertThat(job.getValue().prompt()).contains("second image", "middle panel", "창밖을 보고 있어요");
        verify(guard).checkRate(USER_ID);
        verify(guard).checkBudget();
    }

    private static final String NEW_PHOTO = "dev/webtoon-source/1/new.jpg";

    @Test
    void 새_사진을_보내면_검사한_뒤_그_사진으로_작업을_예약하고_수정_건에_새_사진을_담는다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        stubReserve(parent, 0, 0);

        service.create(USER_ID, 6L, requestWithPhoto(RevisionType.SOURCE_IMAGE, 2, " " + NEW_PHOTO + " "));

        verify(photoChecker).check(USER_ID, NEW_PHOTO, 2);
        ArgumentCaptor<WebtoonGeneration> saved = ArgumentCaptor.forClass(WebtoonGeneration.class);
        verify(generationRepository).save(saved.capture());
        assertThat(saved.getValue().getSourceImageUrls()).containsExactly(NEW_PHOTO);
        assertThat(parent.getSourceImageUrls()).as("선택하기 전에는 부모의 원본 사진을 바꾸지 않는다").isEqualTo(SOURCES);

        ArgumentCaptor<GenerationJobRunner.RevisionJob> job = ArgumentCaptor.forClass(GenerationJobRunner.RevisionJob.class);
        verify(jobRunner).submitRevision(job.capture());
        assertThat(job.getValue().sourceKey()).isEqualTo(NEW_PHOTO);
        assertThat(job.getValue().prompt()).contains("a new photo of the pet", "middle panel");
    }

    @Test
    void 새_사진을_안_보내면_수정_건에_사진을_담지_않는다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        stubReserve(parent, 0, 0);

        service.create(USER_ID, 6L, requestWithPhoto(RevisionType.SOURCE_IMAGE, 1, "  "));

        verifyNoInteractions(photoChecker);
        ArgumentCaptor<WebtoonGeneration> saved = ArgumentCaptor.forClass(WebtoonGeneration.class);
        verify(generationRepository).save(saved.capture());
        assertThat(saved.getValue().getSourceImageUrls()).isEmpty();
    }

    @Test
    void 완성된_결과에서_수정에_새_사진을_보내면_400이다() {
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(succeededParent()));

        assertCode(() -> service.create(USER_ID, 6L, requestWithPhoto(RevisionType.COMPLETED_RESULT, 1, NEW_PHOTO)),
                CustomErrorCode.INVALID_INPUT);

        verifyNoInteractions(photoChecker, jobRunner);
        verify(generationRepository, never()).save(any());
    }

    @Test
    void 이미_쓰는_원본_사진을_새_사진으로_보내면_400이다() {
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(succeededParent()));

        assertCode(() -> service.create(USER_ID, 6L, requestWithPhoto(RevisionType.SOURCE_IMAGE, 1, SOURCES.get(2))),
                CustomErrorCode.INVALID_INPUT);

        verifyNoInteractions(photoChecker, jobRunner);
        verify(generationRepository, never()).save(any());
    }

    @Test
    void 새_사진이_동물_사진이_아니면_수정_건을_저장하지_않고_거절한다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        doThrow(new CustomException(CustomErrorCode.NOT_ANIMAL_PHOTO, Map.of("invalidCuts", List.of(2))))
                .when(photoChecker).check(USER_ID, NEW_PHOTO, 2);

        assertCode(() -> service.create(USER_ID, 6L, requestWithPhoto(RevisionType.SOURCE_IMAGE, 2, NEW_PHOTO)),
                CustomErrorCode.NOT_ANIMAL_PHOTO);

        verify(generationRepository, never()).findUserForUpdate(any());
        verify(generationRepository, never()).save(any());
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 원본_이미지_변경_수정은_설명이_비어_있어도_사진만으로_다시_그린다() {
        for (String blank : new String[]{null, "", "   "}) {
            WebtoonGeneration parent = succeededParent();
            when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
            stubFilesExist();
            stubReserve(parent, 0, 0);

            GenerationCreateResponse response = service.create(USER_ID, 6L,
                    new RevisionCreateRequest(RevisionType.SOURCE_IMAGE, 2, blank, null));

            assertThat(response.generationId()).isEqualTo(55L);
        }

        ArgumentCaptor<WebtoonGeneration> saved = ArgumentCaptor.forClass(WebtoonGeneration.class);
        verify(generationRepository, org.mockito.Mockito.times(3)).save(saved.capture());
        assertThat(saved.getAllValues()).allSatisfy(revision -> assertThat(revision.getPrompt()).isNull());

        ArgumentCaptor<GenerationJobRunner.RevisionJob> job = ArgumentCaptor.forClass(GenerationJobRunner.RevisionJob.class);
        verify(jobRunner, org.mockito.Mockito.times(3)).submitRevision(job.capture());
        assertThat(job.getAllValues()).allSatisfy(j -> {
            assertThat(j.sourceKey()).isEqualTo(SOURCES.get(1));
            assertThat(j.prompt()).contains("second image", "middle panel", "based on the second image")
                    .doesNotContain("with this change");
        });
    }

    @Test
    void 완성된_결과에서_수정은_설명이_비어_있으면_400이다() {
        for (String blank : new String[]{null, "", "   "}) {
            WebtoonGeneration parent = succeededParent();
            lenient().when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));

            assertCode(() -> service.create(USER_ID, 6L, new RevisionCreateRequest(RevisionType.COMPLETED_RESULT, 1, blank, null)),
                    CustomErrorCode.INVALID_INPUT);
        }

        verify(generationRepository, never()).save(any());
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 완성된_결과에서_수정은_원본_사진을_보내지_않는다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        stubReserve(parent, 0, 0);

        service.create(USER_ID, 6L, request(RevisionType.COMPLETED_RESULT, 3));

        ArgumentCaptor<GenerationJobRunner.RevisionJob> job = ArgumentCaptor.forClass(GenerationJobRunner.RevisionJob.class);
        verify(jobRunner).submitRevision(job.capture());
        assertThat(job.getValue().sourceKey()).isNull();
        assertThat(job.getValue().cutIndex()).isEqualTo(3);
        assertThat(job.getValue().prompt()).contains("bottom panel").doesNotContain("second image");
    }

    @Test
    void 내_생성_건이_아니면_404이다() {
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.empty());

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.GENERATION_NOT_FOUND);
    }

    @Test
    void 수정한_결과는_다시_수정할_수_없다() {
        WebtoonGeneration revision = WebtoonGeneration.createRevision(succeededParent(), 2, "x",
                LocalDateTime.of(2026, 10, 28, 14, 0));
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(revision));

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.REVISION_NOT_ALLOWED);
    }

    @Test
    void 완성되지_않았거나_파일이_지워진_생성_건은_409이다() {
        WebtoonGeneration processing = WebtoonGeneration.create(mock(User.class), mock(Pet.class), null, "LINE_ART",
                SOURCES, LocalDate.of(2026, 10, 28), LocalDateTime.of(2026, 10, 28, 13, 0));
        WebtoonGeneration cleared = succeededParent();
        cleared.clearFiles();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(processing), Optional.of(cleared));

        for (int i = 0; i < 2; i++) {
            assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.COMPLETED_RESULT, 1)),
                    CustomErrorCode.GENERATION_NOT_READY);
        }
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 읽을_파일이_없으면_작업을_예약하지_않고_409이다() {
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(succeededParent()));
        when(storageService.exists(MERGED)).thenReturn(true);
        when(storageService.exists(SOURCES.get(0))).thenReturn(false);

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.GENERATION_NOT_READY);

        verifyNoInteractions(jobRunner);
        verify(generationRepository, never()).save(any());
    }

    @Test
    void 이미_수정한_생성_건은_409이고_한도를_보지_않는다() {
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(succeededParent()));
        stubFilesExist();
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(mock(User.class)));
        when(generationRepository.existsByParent_IdAndKind(6L, "REVISION")).thenReturn(true);

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.REVISION_ALREADY_USED);

        verifyNoInteractions(quotaService);
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 월_한도와_하루_한도를_넘으면_429이고_저장하지_않는다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(mock(User.class)));
        when(generationRepository.existsByParent_IdAndKind(6L, "REVISION")).thenReturn(false);
        when(quotaService.usedThisMonth(USER_ID)).thenReturn(20L, 3L);
        when(quotaService.usedToday(USER_ID)).thenReturn(2L);

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.MONTHLY_LIMIT_EXCEEDED);
        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.DAILY_LIMIT_EXCEEDED);

        verify(generationRepository, never()).save(any());
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 호출_제한에_걸리면_그대로_돌려준다() {
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(succeededParent()));
        stubFilesExist();
        doThrow(new CustomException(CustomErrorCode.RATE_LIMITED)).when(guard).checkRate(USER_ID);

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.RATE_LIMITED);
    }

    @Test
    void 처리_대기열이_가득_차면_503이고_수정_기회를_쓰지_않도록_행을_지운다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        stubReserve(parent, 0, 0);
        doThrow(new RejectedExecutionException("full")).when(jobRunner).submitRevision(any());

        assertCode(() -> service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1)),
                CustomErrorCode.GENERATION_BUSY);

        verify(generationRepository).deleteById(55L);
    }

    @Test
    void 검수_계정은_일_월_한도를_넘어도_수정할_수_있다() {
        WebtoonGeneration parent = succeededParent();
        when(generationRepository.findByIdAndUser_Id(6L, USER_ID)).thenReturn(Optional.of(parent));
        stubFilesExist();
        User reviewer = mock(User.class);
        when(reviewer.isReviewAccount()).thenReturn(true);
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(Optional.of(reviewer));
        when(generationRepository.existsByParent_IdAndKind(6L, "REVISION")).thenReturn(false);
        when(generationRepository.findById(6L)).thenReturn(Optional.of(parent));
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            WebtoonGeneration saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 56L);
            return saved;
        });

        service.create(USER_ID, 6L, request(RevisionType.SOURCE_IMAGE, 1));

        verify(quotaService, never()).usedToday(any());
        verify(quotaService, never()).usedThisMonth(any());
        verify(jobRunner).submitRevision(any());
    }
}
