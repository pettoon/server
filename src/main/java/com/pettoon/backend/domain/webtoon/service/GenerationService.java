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
import java.awt.image.BufferedImage;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * D-1 만화 생성 요청. 순서와 이유는 docs/이미지_생성_파이프라인.md 참고.
 *
 * <p>이 클래스는 트랜잭션 밖에서 동작한다. 사진 내려받기와 판별(수 초)이 DB 연결을 잡고 있지 않도록,
 * 한도 확인과 생성 건 저장만 짧은 트랜잭션으로 한다.
 */
@Slf4j
@Service
public class GenerationService {

    private static final int SOURCE_COUNT = 3;

    /**
     * 사진은 가로:세로 2:1로 맞춘다. 앱의 자르기 프레임과 같은 비율이고, 생성 결과의 컷도 약 2:1이며,
     * 3장을 세로로 이으면 생성 출력(1024×1536)과 같은 2:3이 된다.
     */
    private static final int GENERATE_WIDTH = 768;
    private static final int GENERATE_HEIGHT = 384;
    private static final int CLASSIFY_WIDTH = 512;
    private static final int CLASSIFY_HEIGHT = 256;

    /** 사진을 한꺼번에 디코딩하는 요청 수. 큰 사진 여러 장이 동시에 메모리에 올라가는 것을 막는다. */
    private static final int PREPARE_PERMITS = 2;
    private static final long PREPARE_WAIT_SECONDS = 5;

    private final FileService fileService;
    private final StorageService storageService;
    private final EntityManager entityManager;
    private final WebtoonGenerationRepository generationRepository;
    private final WebtoonRepository webtoonRepository;
    private final GenerationQuotaService quotaService;
    private final GenerationQuotaProperties quotaProperties;
    private final GenerationGuard guard;
    private final ImageProcessor imageProcessor;
    private final AnimalClassifier animalClassifier;
    private final GenerationJobRunner jobRunner;
    private final StylePromptResolver stylePromptResolver;
    private final PromptGuard promptGuard;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final Semaphore prepareGate = new Semaphore(PREPARE_PERMITS);

    public GenerationService(FileService fileService,
                             StorageService storageService,
                             EntityManager entityManager,
                             WebtoonGenerationRepository generationRepository,
                             WebtoonRepository webtoonRepository,
                             GenerationQuotaService quotaService,
                             GenerationQuotaProperties quotaProperties,
                             GenerationGuard guard,
                             ImageProcessor imageProcessor,
                             AnimalClassifier animalClassifier,
                             GenerationJobRunner jobRunner,
                             StylePromptResolver stylePromptResolver,
                             PromptGuard promptGuard,
                             Clock clock,
                             PlatformTransactionManager transactionManager) {
        this.fileService = fileService;
        this.storageService = storageService;
        this.entityManager = entityManager;
        this.generationRepository = generationRepository;
        this.webtoonRepository = webtoonRepository;
        this.quotaService = quotaService;
        this.quotaProperties = quotaProperties;
        this.guard = guard;
        this.imageProcessor = imageProcessor;
        this.animalClassifier = animalClassifier;
        this.jobRunner = jobRunner;
        this.stylePromptResolver = stylePromptResolver;
        this.promptGuard = promptGuard;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public GenerationCreateResponse create(Long userId, GenerationCreateRequest request) {
        List<String> keys = request.sourceImageKeys();
        if (new HashSet<>(keys).size() != SOURCE_COUNT) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "사진 3장은 서로 달라야 합니다.");
        }
        keys.forEach(key -> fileService.requireOwnedKey(userId, FilePurpose.WEBTOON_SOURCE, key));

        Long petId = generationRepository.findPetIdByUserId(userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.PET_REQUIRED));
        LocalDate replaceDate = replaceDateOf(userId, request.replaceWebtoonId());

        String style = request.style().trim();
        String story = request.prompt() == null || request.prompt().isBlank() ? null : request.prompt().trim();
        boolean testPrompt = request.testPrompt() != null && !request.testPrompt().isBlank();
        // 문구를 못 찾으면 비용이 드는 판별 전에 실패한다
        String styleText = stylePromptResolver.resolve(style, request.testPrompt());

        guard.checkRate(userId);
        guard.checkBudget();
        // 비용이 드는 사진 판별·이미지 생성 전에 상황 설명을 검사한다
        promptGuard.check(userId, story);

        Prepared prepared = prepareImages(keys);
        requireAnimalPhotos(prepared.classifyJpeg());

        Reservation reservation = reserve(userId, petId, story, style, keys, replaceDate);
        if (testPrompt) {
            log.info("디자인 시험용 그림체 문구(testPrompt)로 만듭니다. generationId={} style={} length={}",
                    reservation.generationId(), style, styleText.length());
        }

        try {
            jobRunner.submit(new GenerationJobRunner.Job(
                    reservation.generationId(), userId, prepared.generateJpeg(), GenerationPrompt.build(styleText, story)));
        } catch (RejectedExecutionException e) {
            release(reservation.generationId());
            throw new CustomException(CustomErrorCode.GENERATION_BUSY);
        }

        return new GenerationCreateResponse(reservation.generationId(), WebtoonGeneration.PROCESSING,
                reservation.remainingToday(), reservation.remainingThisMonth());
    }

    private record Prepared(byte[] generateJpeg, byte[] classifyJpeg) {
    }

    /**
     * 웹툰 상세의 재생성이면 바꿀 만화의 기록 날짜. 기록 날짜는 원래 오늘만 되지만, 그 날짜의 만화를 바꾸는
     * 재생성은 과거 날짜도 허용한다(2026-10-28 결정). 내 만화가 아니면 404이다.
     */
    private LocalDate replaceDateOf(Long userId, Long replaceWebtoonId) {
        if (replaceWebtoonId == null) {
            return null;
        }
        return webtoonRepository.findByIdAndUser_Id(replaceWebtoonId, userId)
                .map(Webtoon::getRecordDate)
                .orElseThrow(() -> new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND));
    }

    private record Reservation(Long generationId, long remainingToday, long remainingThisMonth) {
    }

    /** 사진 3장을 내려받아 2:1로 맞추고, 생성용(768×384)과 판별용(512×256)으로 각각 세로로 합친다. */
    private Prepared prepareImages(List<String> keys) {
        for (String key : keys) {
            if (!storageService.exists(key)) {
                throw new CustomException(CustomErrorCode.INVALID_FILE_KEY, "업로드되지 않은 사진이 있어요.");
            }
        }
        boolean acquired;
        try {
            acquired = prepareGate.tryAcquire(PREPARE_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CustomException(CustomErrorCode.GENERATION_BUSY);
        }
        if (!acquired) {
            throw new CustomException(CustomErrorCode.GENERATION_BUSY);
        }
        try {
            List<BufferedImage> photos = keys.stream()
                    .map(key -> imageProcessor.toPanel(storageService.get(key), GENERATE_WIDTH, GENERATE_HEIGHT))
                    .toList();
            byte[] generateJpeg = imageProcessor.mergeVertical(photos);
            byte[] classifyJpeg = imageProcessor.mergeVertical(photos.stream()
                    .map(photo -> imageProcessor.fit(photo, CLASSIFY_WIDTH, CLASSIFY_HEIGHT))
                    .toList());
            return new Prepared(generateJpeg, classifyJpeg);
        } finally {
            prepareGate.release();
        }
    }

    /** 컷마다 동물 사진인지 확인한다. 하나라도 아니면 422이고, 생성 건과 한도 차감은 없다. */
    private void requireAnimalPhotos(byte[] classifyJpeg) {
        List<PhotoCategory> categories;
        try {
            categories = animalClassifier.classify(classifyJpeg);
        } catch (AiCallException e) {
            log.error("동물 판별 호출 실패 status={} : {}", e.getStatus(), e.getMessage());
            throw new CustomException(CustomErrorCode.AI_SERVICE_ERROR);
        }
        List<Integer> invalidCuts = IntStream.range(0, SOURCE_COUNT)
                .filter(i -> categories.get(i) != PhotoCategory.ANIMAL_PHOTO)
                .map(i -> i + 1)
                .boxed()
                .toList();
        if (!invalidCuts.isEmpty()) {
            throw new CustomException(CustomErrorCode.NOT_ANIMAL_PHOTO, Map.of("invalidCuts", invalidCuts));
        }
    }

    /**
     * 사용자 행을 잠근 채로 한도를 확인하고 생성 건을 저장한다. 같은 사용자가 동시에 요청해도 한도를 넘지 않는다.
     * 월 한도를 먼저 확인한다. 기록 날짜는 재생성이면 바꿀 만화의 날짜, 아니면 오늘(한국 시간)이다.
     */
    private Reservation reserve(Long userId, Long petId, String story, String style, List<String> keys,
                                LocalDate replaceDate) {
        return transaction.execute(status -> {
            Pet pet = entityManager.getReference(Pet.class, petId);
            User user = generationRepository.findUserForUpdate(userId)
                    .orElseThrow(() -> new CustomException(CustomErrorCode.INVALID_INPUT));

            // 스토어 검수 계정은 일·월 한도를 적용하지 않는다(서비스 전체 예산과 1분 호출 제한은 그대로 적용)
            boolean unlimited = user.isReviewAccount();
            long usedThisMonth = unlimited ? 0 : quotaService.usedThisMonth(userId);
            if (!unlimited && usedThisMonth >= quotaProperties.monthlyLimit()) {
                throw new CustomException(CustomErrorCode.MONTHLY_LIMIT_EXCEEDED);
            }
            long usedToday = unlimited ? 0 : quotaService.usedToday(userId);
            if (!unlimited && usedToday >= quotaProperties.dailyLimit()) {
                throw new CustomException(CustomErrorCode.DAILY_LIMIT_EXCEEDED);
            }

            LocalDateTime now = LocalDateTime.now(clock);
            LocalDate recordDate = replaceDate == null ? now.toLocalDate() : replaceDate;
            WebtoonGeneration generation = generationRepository.save(WebtoonGeneration.create(
                    user, pet, story, style, keys, recordDate, now));
            return new Reservation(generation.getId(),
                    unlimited ? GenerationQuotaService.UNLIMITED : quotaProperties.dailyLimit() - usedToday - 1,
                    unlimited ? GenerationQuotaService.UNLIMITED : quotaProperties.monthlyLimit() - usedThisMonth - 1);
        });
    }

    /** 작업을 예약하지 못했으면 이미지 생성 API를 호출하지 않았으므로 한도에서 뺀다. */
    private void release(Long generationId) {
        transaction.executeWithoutResult(status -> generationRepository.findById(generationId)
                .ifPresent(generation -> {
                    generation.clearAiRequest();
                    generation.markFailed("서버가 바빠서 만들지 못했어요.");
                }));
    }
}
