package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.dto.GenerationCreateResponse;
import com.pettoon.backend.domain.webtoon.dto.RevisionCreateRequest;
import com.pettoon.backend.domain.webtoon.dto.RevisionType;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * E-1 컷 수정 요청. 완성된 생성 건(부모)의 컷 하나를 다시 만든다. 생성 건당 1회이고 하루·월 한도에 포함된다.
 *
 * <p>D-1과 같이 트랜잭션 밖에서 동작하고, 한도 확인과 수정 건 저장만 짧은 트랜잭션으로 한다.
 * 수정 결과의 선택(수정 전/후, E-2)은 이 API가 다루지 않는다.
 */
@Slf4j
@Service
public class RevisionService {

    private static final int CUT_COUNT = 3;

    private final WebtoonGenerationRepository generationRepository;
    private final GenerationQuotaService quotaService;
    private final GenerationQuotaProperties quotaProperties;
    private final GenerationGuard guard;
    private final StorageService storageService;
    private final GenerationJobRunner jobRunner;
    private final PromptGuard promptGuard;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public RevisionService(WebtoonGenerationRepository generationRepository,
                           GenerationQuotaService quotaService,
                           GenerationQuotaProperties quotaProperties,
                           GenerationGuard guard,
                           StorageService storageService,
                           GenerationJobRunner jobRunner,
                           PromptGuard promptGuard,
                           Clock clock,
                           PlatformTransactionManager transactionManager) {
        this.generationRepository = generationRepository;
        this.quotaService = quotaService;
        this.quotaProperties = quotaProperties;
        this.guard = guard;
        this.storageService = storageService;
        this.jobRunner = jobRunner;
        this.promptGuard = promptGuard;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public GenerationCreateResponse create(Long userId, Long parentId, RevisionCreateRequest request) {
        // 원본 이미지 변경은 사진만 바꿔 다시 그릴 수 있어 설명을 비워도 되고, 완성된 결과에서 수정은 설명이 필수다.
        String prompt = request.prompt() == null ? "" : request.prompt().trim();
        if (prompt.isEmpty() && request.revisionType() != RevisionType.SOURCE_IMAGE) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT, "수정 내용은 필수입니다.");
        }

        WebtoonGeneration parent = generationRepository.findByIdAndUser_Id(parentId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));
        if (parent.isRevision()) {
            throw new CustomException(CustomErrorCode.REVISION_NOT_ALLOWED);
        }
        List<String> cutKeys = parent.getResultCutImageUrls();
        if (!WebtoonGeneration.SUCCEEDED.equals(parent.getStatus()) || parent.getResultImageUrl() == null
                || cutKeys == null || cutKeys.size() != CUT_COUNT) {
            throw new CustomException(CustomErrorCode.GENERATION_NOT_READY);
        }

        int cutIndex = request.cutIndex();
        String sourceKey = null;
        if (request.revisionType() == RevisionType.SOURCE_IMAGE) {
            List<String> sources = parent.getSourceImageUrls();
            if (sources == null || sources.size() != CUT_COUNT) {
                throw new CustomException(CustomErrorCode.GENERATION_NOT_READY);
            }
            sourceKey = sources.get(cutIndex - 1);
        }
        requireExists(parent.getResultImageUrl(), sourceKey, cutKeys);

        guard.checkRate(userId);
        guard.checkBudget();
        promptGuard.check(userId, prompt);

        Reservation reservation = reserve(userId, parentId, cutIndex, prompt.isEmpty() ? null : prompt);

        try {
            jobRunner.submitRevision(new GenerationJobRunner.RevisionJob(
                    reservation.revisionId(), userId, parent.getResultImageUrl(), List.copyOf(cutKeys), sourceKey,
                    cutIndex, GenerationPrompt.buildRevision(sourceKey != null, cutIndex, prompt)));
        } catch (RejectedExecutionException e) {
            // 이미지 생성 API를 호출하지 않았으니, 수정 기회(생성 건당 1회)도 쓰지 않은 것으로 하려고 행을 지운다.
            transaction.executeWithoutResult(status -> generationRepository.deleteById(reservation.revisionId()));
            throw new CustomException(CustomErrorCode.GENERATION_BUSY);
        }

        return new GenerationCreateResponse(reservation.revisionId(), WebtoonGeneration.PROCESSING,
                reservation.remainingToday(), reservation.remainingThisMonth());
    }

    private record Reservation(Long revisionId, long remainingToday, long remainingThisMonth) {
    }

    /** 작업이 읽을 파일이 있는지 미리 확인해, 없으면 처리 중으로 두지 않고 바로 알린다. */
    private void requireExists(String mergedKey, String sourceKey, List<String> cutKeys) {
        if (!storageService.exists(mergedKey) || (sourceKey != null && !storageService.exists(sourceKey))) {
            throw new CustomException(CustomErrorCode.GENERATION_NOT_READY);
        }
        for (String cutKey : cutKeys) {
            if (!storageService.exists(cutKey)) {
                throw new CustomException(CustomErrorCode.GENERATION_NOT_READY);
            }
        }
    }

    /**
     * 사용자 행을 잠근 채로 수정 가능 여부와 한도를 확인하고 수정 건을 저장한다.
     * 같은 사용자의 동시 요청도 수정 1회·한도를 넘지 않는다. 월 한도를 먼저 확인한다.
     */
    private Reservation reserve(Long userId, Long parentId, int cutIndex, String prompt) {
        return transaction.execute(status -> {
            generationRepository.findUserForUpdate(userId)
                    .orElseThrow(() -> new CustomException(CustomErrorCode.INVALID_INPUT));

            if (generationRepository.existsByParent_IdAndKind(parentId, WebtoonGeneration.KIND_REVISION)) {
                throw new CustomException(CustomErrorCode.REVISION_ALREADY_USED);
            }
            long usedThisMonth = quotaService.usedThisMonth(userId);
            if (usedThisMonth >= quotaProperties.monthlyLimit()) {
                throw new CustomException(CustomErrorCode.MONTHLY_LIMIT_EXCEEDED);
            }
            long usedToday = quotaService.usedToday(userId);
            if (usedToday >= quotaProperties.dailyLimit()) {
                throw new CustomException(CustomErrorCode.DAILY_LIMIT_EXCEEDED);
            }

            WebtoonGeneration parent = generationRepository.findById(parentId)
                    .orElseThrow(() -> new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));
            WebtoonGeneration revision = generationRepository.save(WebtoonGeneration.createRevision(
                    parent, cutIndex, prompt, LocalDateTime.now(clock)));
            return new Reservation(revision.getId(),
                    quotaProperties.dailyLimit() - usedToday - 1,
                    quotaProperties.monthlyLimit() - usedThisMonth - 1);
        });
    }
}
