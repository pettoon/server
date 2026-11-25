package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.file.dto.FilePurpose;
import com.pettoon.backend.domain.file.service.FileService;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.dto.GenerationCreateRequest;
import com.pettoon.backend.domain.webtoon.dto.GenerationCreateResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.ai.AiCallException;
import com.pettoon.backend.global.ai.AnimalClassifier;
import com.pettoon.backend.global.ai.PhotoCategory;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.image.ImageProcessor;
import com.pettoon.backend.global.storage.StorageService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.awt.image.BufferedImage;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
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
class GenerationServiceTest {

    private static final Long USER_ID = 1L;
    private static final List<String> KEYS = List.of(
            "dev/webtoon-source/1/a.jpg", "dev/webtoon-source/1/b.jpg", "dev/webtoon-source/1/c.jpg");
    private static final byte[] GENERATE_JPEG = {1, 1, 1};
    private static final byte[] CLASSIFY_JPEG = {2, 2, 2};

    @Mock private FileService fileService;
    @Mock private StorageService storageService;
    @Mock private EntityManager entityManager;
    @Mock private WebtoonGenerationRepository generationRepository;
    @Mock private WebtoonRepository webtoonRepository;
    @Mock private GenerationQuotaService quotaService;
    @Mock private GenerationGuard guard;
    @Mock private ImageProcessor imageProcessor;
    @Mock private AnimalClassifier animalClassifier;
    @Mock private GenerationJobRunner jobRunner;
    @Mock private StylePromptResolver stylePromptResolver;
    @Mock private PromptGuard promptGuard;
    @Mock private PlatformTransactionManager transactionManager;

    private Pet pet;
    private User user;
    private GenerationService service;

    @BeforeEach
    void setUp() {
        pet = mock(Pet.class);
        user = mock(User.class);
        lenient().when(entityManager.getReference(Pet.class, 10L)).thenReturn(pet);
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        // 시험용 문구가 있으면 그 값, 없으면 공통코드 문구 대신 "STYLE TEXT"
        lenient().when(stylePromptResolver.resolve(any(), any())).thenAnswer(invocation -> {
            String testPrompt = invocation.getArgument(1);
            return testPrompt != null && !testPrompt.isBlank() ? testPrompt.trim() : "STYLE TEXT";
        });

        // 2026-10-28 14:30 KST
        Clock clock = Clock.fixed(Instant.parse("2026-10-28T05:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new GenerationService(fileService, storageService, entityManager, generationRepository,
                webtoonRepository, quotaService, new GenerationQuotaProperties(2, 20, 10000, 25, 10), guard,
                imageProcessor, animalClassifier, jobRunner, stylePromptResolver, promptGuard, clock, transactionManager);
    }

    private GenerationCreateRequest request(String style, String prompt, List<String> keys) {
        return new GenerationCreateRequest(prompt, style, keys, null, null);
    }

    /** 요청이 사진 준비와 판별 단계까지 갈 수 있게 필요한 가짜 동작을 만든다. */
    private void stubUntilClassify(List<PhotoCategory> categories) {
        when(generationRepository.findPetIdByUserId(USER_ID)).thenReturn(java.util.Optional.of(10L));
        when(storageService.exists(any())).thenReturn(true);
        when(storageService.get(any())).thenReturn(new byte[] {9});
        BufferedImage photo = new BufferedImage(2, 1, BufferedImage.TYPE_INT_RGB);
        // 사진은 2:1로 맞춘다: 생성용 768×384, 판별용 512×256
        when(imageProcessor.toPanel(any(), org.mockito.ArgumentMatchers.eq(768), org.mockito.ArgumentMatchers.eq(384)))
                .thenReturn(photo);
        when(imageProcessor.fit(any(), org.mockito.ArgumentMatchers.eq(512), org.mockito.ArgumentMatchers.eq(256)))
                .thenReturn(photo);
        when(imageProcessor.mergeVertical(any())).thenReturn(GENERATE_JPEG, CLASSIFY_JPEG);
        when(animalClassifier.classify(CLASSIFY_JPEG)).thenReturn(categories);
    }

    private void stubReserve(long usedThisMonth, long usedToday) {
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(java.util.Optional.of(user));
        when(quotaService.usedThisMonth(USER_ID)).thenReturn(usedThisMonth);
        when(quotaService.usedToday(USER_ID)).thenReturn(usedToday);
    }

    private static final List<PhotoCategory> ALL_ANIMALS = List.of(
            PhotoCategory.ANIMAL_PHOTO, PhotoCategory.ANIMAL_PHOTO, PhotoCategory.ANIMAL_PHOTO);

    @Test
    void 상황_설명이_부적절하면_사진_판별과_생성_건_저장_없이_거절한다() {
        when(generationRepository.findPetIdByUserId(USER_ID)).thenReturn(java.util.Optional.of(10L));
        doThrow(new CustomException(CustomErrorCode.INAPPROPRIATE_PROMPT)).when(promptGuard).check(USER_ID, "나쁜 장면");

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", "나쁜 장면", KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INAPPROPRIATE_PROMPT));

        verifyNoInteractions(animalClassifier, imageProcessor, jobRunner);
        verify(generationRepository, never()).findUserForUpdate(any());
    }

    @Test
    void 정상_요청은_생성_건을_저장하고_작업을_예약한_뒤_남은_횟수를_돌려준다() {
        stubUntilClassify(ALL_ANIMALS);
        stubReserve(5, 0);
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            WebtoonGeneration saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 77L);
            return saved;
        });

        GenerationCreateResponse response = service.create(USER_ID, request("LINE_ART", " 산책 가요 ", KEYS));

        assertThat(response.generationId()).isEqualTo(77L);
        assertThat(response.status()).isEqualTo("PROCESSING");
        assertThat(response.remainingToday()).isEqualTo(1);        // 하루 2회 중 이번 요청까지 1회 사용
        assertThat(response.remainingThisMonth()).isEqualTo(14);   // 월 20회 중 6회 사용

        ArgumentCaptor<WebtoonGeneration> saved = ArgumentCaptor.forClass(WebtoonGeneration.class);
        verify(generationRepository).save(saved.capture());
        WebtoonGeneration generation = saved.getValue();
        assertThat(generation.getStatus()).isEqualTo("PROCESSING");
        assertThat(generation.getKind()).isEqualTo("CREATE");
        assertThat(generation.getStyle()).isEqualTo("LINE_ART");
        assertThat(generation.getPrompt()).isEqualTo("산책 가요");
        assertThat(generation.getSourceImageUrls()).isEqualTo(KEYS);
        assertThat(generation.getRecordDate()).isEqualTo(LocalDate.of(2026, 10, 28));
        assertThat(generation.getAiRequestedAt()).isEqualTo(LocalDateTime.of(2026, 10, 28, 14, 30));

        ArgumentCaptor<GenerationJobRunner.Job> job = ArgumentCaptor.forClass(GenerationJobRunner.Job.class);
        verify(jobRunner).submit(job.capture());
        assertThat(job.getValue().generationId()).isEqualTo(77L);
        assertThat(job.getValue().userId()).isEqualTo(USER_ID);
        assertThat(job.getValue().mergedJpeg()).isEqualTo(GENERATE_JPEG);
        assertThat(job.getValue().prompt()).contains("STYLE TEXT", "산책 가요");
        verify(stylePromptResolver).resolve("LINE_ART", null);

        verify(guard).checkRate(USER_ID);
        verify(guard).checkBudget();
        for (String key : KEYS) {
            verify(fileService).requireOwnedKey(USER_ID, FilePurpose.WEBTOON_SOURCE, key);
        }
    }

    @Test
    void 재생성이면_바꿀_만화의_기록_날짜로_만든다() {
        Webtoon existing = mock(Webtoon.class);
        when(existing.getRecordDate()).thenReturn(LocalDate.of(2026, 10, 21));
        when(webtoonRepository.findByIdAndUser_Id(30L, USER_ID)).thenReturn(java.util.Optional.of(existing));
        stubUntilClassify(ALL_ANIMALS);
        stubReserve(0, 0);
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            WebtoonGeneration saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 78L);
            return saved;
        });

        service.create(USER_ID, new GenerationCreateRequest("다시", "LINE_ART", KEYS, 30L, null));

        ArgumentCaptor<WebtoonGeneration> saved = ArgumentCaptor.forClass(WebtoonGeneration.class);
        verify(generationRepository).save(saved.capture());
        assertThat(saved.getValue().getRecordDate()).isEqualTo(LocalDate.of(2026, 10, 21));
        // 한도는 요청한 날(오늘) 기준이다
        assertThat(saved.getValue().getAiRequestedAt()).isEqualTo(LocalDateTime.of(2026, 10, 28, 14, 30));
    }

    @Test
    void 바꿀_만화가_내_만화가_아니면_사진을_처리하기_전에_404이다() {
        when(generationRepository.findPetIdByUserId(USER_ID)).thenReturn(java.util.Optional.of(10L));
        when(webtoonRepository.findByIdAndUser_Id(99L, USER_ID)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.create(USER_ID, new GenerationCreateRequest(null, "LINE_ART", KEYS, 99L, null)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_NOT_FOUND));
        verifyNoInteractions(imageProcessor, animalClassifier, jobRunner, guard);
        verify(generationRepository, never()).save(any());
    }

    @Test
    void 상황_설명이_비어_있으면_null로_저장하고_모르는_그림체도_막지_않는다() {
        stubUntilClassify(ALL_ANIMALS);
        stubReserve(0, 0);
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            WebtoonGeneration saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 5L);
            return saved;
        });

        service.create(USER_ID, request("NEW_STYLE", "  ", KEYS));

        ArgumentCaptor<WebtoonGeneration> saved = ArgumentCaptor.forClass(WebtoonGeneration.class);
        verify(generationRepository).save(saved.capture());
        assertThat(saved.getValue().getPrompt()).isNull();
        assertThat(saved.getValue().getStyle()).isEqualTo("NEW_STYLE");

        ArgumentCaptor<GenerationJobRunner.Job> job = ArgumentCaptor.forClass(GenerationJobRunner.Job.class);
        verify(jobRunner).submit(job.capture());
        assertThat(job.getValue().prompt()).contains("STYLE TEXT").doesNotContain("NEW_STYLE", "Story");
        verify(stylePromptResolver).resolve("NEW_STYLE", null);
    }

    @Test
    void 시험용_문구가_있으면_그_문구에_3컷_지시와_상황_설명을_붙여_만든다() {
        stubUntilClassify(ALL_ANIMALS);
        stubReserve(0, 0);
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            WebtoonGeneration saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 6L);
            return saved;
        });

        service.create(USER_ID, new GenerationCreateRequest("산책 가요", "LINE_ART", KEYS, null, "  Designer style.  "));

        ArgumentCaptor<GenerationJobRunner.Job> job = ArgumentCaptor.forClass(GenerationJobRunner.Job.class);
        verify(jobRunner).submit(job.capture());
        assertThat(job.getValue().prompt())
                .startsWith("The input is three pet photos stacked vertically")
                .contains("Keep each pet's look. Designer style. Story", "\"산책 가요\"")
                .doesNotContain("STYLE TEXT");
        verify(stylePromptResolver).resolve("LINE_ART", "  Designer style.  ");
    }

    @Test
    void 동물_사진이_아닌_컷이_있으면_422와_컷_번호를_돌려주고_아무것도_저장하지_않는다() {
        stubUntilClassify(List.of(PhotoCategory.ANIMAL_PHOTO, PhotoCategory.NONE, PhotoCategory.TOY_OR_DRAWING));

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e -> {
                    assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.NOT_ANIMAL_PHOTO);
                    assertThat(e.getData()).isEqualTo(Map.of("invalidCuts", List.of(2, 3)));
                });

        verify(generationRepository, never()).save(any());
        verifyNoInteractions(jobRunner);
        verifyNoInteractions(quotaService);
    }

    @Test
    void 월_한도를_넘었으면_429이고_하루_한도보다_먼저_확인한다() {
        stubUntilClassify(ALL_ANIMALS);
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(java.util.Optional.of(user));
        when(quotaService.usedThisMonth(USER_ID)).thenReturn(20L);

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.MONTHLY_LIMIT_EXCEEDED));

        verify(generationRepository, never()).save(any());
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 하루_한도를_넘었으면_429이다() {
        stubUntilClassify(ALL_ANIMALS);
        stubReserve(3, 2);

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.DAILY_LIMIT_EXCEEDED));

        verify(generationRepository, never()).save(any());
        verifyNoInteractions(jobRunner);
    }

    @Test
    void 반려동물이_없으면_404이고_호출_제한도_세지_않는다() {
        when(generationRepository.findPetIdByUserId(USER_ID)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.PET_REQUIRED));

        verifyNoInteractions(guard);
    }

    @Test
    void 같은_사진을_두_번_보내면_400이다() {
        List<String> duplicated = List.of(KEYS.get(0), KEYS.get(0), KEYS.get(2));

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, duplicated)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_INPUT));

        verifyNoInteractions(generationRepository);
    }

    @Test
    void 내_사진이_아닌_키는_그대로_400으로_막는다() {
        lenient().doThrow(new CustomException(CustomErrorCode.INVALID_FILE_KEY))
                .when(fileService).requireOwnedKey(USER_ID, FilePurpose.WEBTOON_SOURCE, KEYS.get(1));

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_FILE_KEY));

        verifyNoInteractions(guard);
    }

    @Test
    void 업로드되지_않은_사진이_있으면_400이고_판별을_부르지_않는다() {
        when(generationRepository.findPetIdByUserId(USER_ID)).thenReturn(java.util.Optional.of(10L));
        when(storageService.exists(KEYS.get(0))).thenReturn(true);
        when(storageService.exists(KEYS.get(1))).thenReturn(false);

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_FILE_KEY));

        verifyNoInteractions(animalClassifier);
    }

    @Test
    void 호출_제한에_걸리면_사진을_읽지_않고_그대로_돌려준다() {
        when(generationRepository.findPetIdByUserId(USER_ID)).thenReturn(java.util.Optional.of(10L));
        doThrow(new CustomException(CustomErrorCode.RATE_LIMITED)).when(guard).checkRate(USER_ID);   // 같은 인자라 엄격 스텁 문제 없음

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.RATE_LIMITED));

        verifyNoInteractions(storageService);
        verifyNoInteractions(animalClassifier);
    }

    @Test
    void 판별_호출이_실패하면_502이고_생성_건을_만들지_않는다() {
        stubUntilClassify(ALL_ANIMALS);
        when(animalClassifier.classify(CLASSIFY_JPEG)).thenThrow(new AiCallException("boom", 500, false));

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.AI_SERVICE_ERROR));

        verify(generationRepository, never()).save(any());
    }

    @Test
    void 처리_대기열이_가득_차면_503이고_한도에서_뺀다() {
        stubUntilClassify(ALL_ANIMALS);
        stubReserve(0, 0);
        WebtoonGeneration[] holder = new WebtoonGeneration[1];
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            holder[0] = invocation.getArgument(0);
            ReflectionTestUtils.setField(holder[0], "id", 9L);
            return holder[0];
        });
        when(generationRepository.findById(9L)).thenAnswer(invocation -> java.util.Optional.of(holder[0]));
        doThrow(new RejectedExecutionException("full")).when(jobRunner).submit(any());

        assertThatThrownBy(() -> service.create(USER_ID, request("LINE_ART", null, KEYS)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.GENERATION_BUSY));

        assertThat(holder[0].getAiRequestedAt()).as("AI를 호출하지 않았으니 한도에서 빠진다").isNull();
        assertThat(holder[0].getStatus()).isEqualTo("FAILED");
    }

    @Test
    void 검수_계정은_일_월_한도를_넘어도_만들_수_있고_사용량을_세지_않는다() {
        stubUntilClassify(ALL_ANIMALS);
        when(user.isReviewAccount()).thenReturn(true);
        when(generationRepository.findUserForUpdate(USER_ID)).thenReturn(java.util.Optional.of(user));
        when(generationRepository.save(any(WebtoonGeneration.class))).thenAnswer(invocation -> {
            WebtoonGeneration saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 78L);
            return saved;
        });

        GenerationCreateResponse response = service.create(USER_ID, request("LINE_ART", null, KEYS));

        assertThat(response.generationId()).isEqualTo(78L);
        assertThat(response.remainingToday()).isEqualTo(GenerationQuotaService.UNLIMITED);
        assertThat(response.remainingThisMonth()).isEqualTo(GenerationQuotaService.UNLIMITED);
        verify(quotaService, never()).usedToday(any());
        verify(quotaService, never()).usedThisMonth(any());
        // 서비스 전체 예산과 1분 호출 제한은 검수 계정에도 적용한다
        verify(guard).checkRate(USER_ID);
        verify(guard).checkBudget();
        verify(jobRunner).submit(any());
    }
}
