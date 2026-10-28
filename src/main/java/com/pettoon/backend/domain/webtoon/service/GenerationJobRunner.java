package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.ai.AiCallException;
import com.pettoon.backend.global.ai.ImageGenerator;
import com.pettoon.backend.global.image.ImageProcessor;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.UploadProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 만화 생성의 비동기 구간: 이미지 생성 호출 → 3컷 자르기 → S3 업로드 → 결과 저장.
 * 앱은 D-2로 폴링해서 결과를 받는다. 실패하면 FAILED로 바꾸고, 원문 오류는 로그에만 남긴다.
 */
@Slf4j
@Component
public class GenerationJobRunner {

    static final String MESSAGE_FAILED = "만화를 만들지 못했어요. 잠시 후 다시 시도해주세요.";
    static final String MESSAGE_REJECTED = "이 사진이나 설명으로는 만화를 만들 수 없어요. 다른 내용으로 시도해주세요.";

    /** 생성 작업에 필요한 값. 합친 사진은 메모리로 넘기고, 원본 사진은 S3에 남아 있다. */
    public record Job(Long generationId, Long userId, byte[] mergedJpeg, String prompt) {
    }

    private final TaskExecutor executor;
    private final ImageGenerator imageGenerator;
    private final ImageProcessor imageProcessor;
    private final StorageService storageService;
    private final UploadProperties uploadProperties;
    private final WebtoonGenerationRepository generationRepository;
    private final TransactionTemplate transaction;
    private final Set<Long> calling = ConcurrentHashMap.newKeySet();

    public GenerationJobRunner(@Qualifier("generationExecutor") TaskExecutor executor,
                               ImageGenerator imageGenerator,
                               ImageProcessor imageProcessor,
                               StorageService storageService,
                               UploadProperties uploadProperties,
                               WebtoonGenerationRepository generationRepository,
                               PlatformTransactionManager transactionManager) {
        this.executor = executor;
        this.imageGenerator = imageGenerator;
        this.imageProcessor = imageProcessor;
        this.storageService = storageService;
        this.uploadProperties = uploadProperties;
        this.generationRepository = generationRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /** 작업을 예약한다. 대기열이 가득 차면 RejectedExecutionException. */
    public void submit(Job job) throws RejectedExecutionException {
        executor.execute(() -> run(job));
    }

    /** 이미지 생성 API를 호출 중인(호출을 시작했고 아직 끝나지 않은) 생성 건. 서버 한 대 기준의 메모리 값이다. */
    public boolean isCalling(Long generationId) {
        return calling.contains(generationId);
    }

    /**
     * 호출 직전에 아직 처리 중인지 확인한다. 중단된 건이면 호출하지 않아 비용이 나가지 않는다.
     * 행을 잠근 채로 호출 중 표시를 하므로, 같은 시점의 중단 요청과 엇갈리지 않는다.
     */
    private boolean beginCall(Long generationId) {
        Boolean go = transaction.execute(status -> {
            WebtoonGeneration generation = generationRepository.findByIdForUpdate(generationId).orElse(null);
            if (generation == null || !generation.isProcessing()) {
                return false;
            }
            calling.add(generationId);
            return true;
        });
        return Boolean.TRUE.equals(go);
    }

    void run(Job job) {
        try {
            if (!beginCall(job.generationId())) {
                log.info("호출 전에 중단된 생성 건이라 이미지 생성을 하지 않습니다. generationId={}", job.generationId());
                return;
            }
        } catch (RuntimeException e) {
            log.error("생성 시작 확인 중 오류 generationId={}", job.generationId(), e);
            fail(job, MESSAGE_FAILED);
            return;
        }
        List<String> uploaded = new ArrayList<>();
        try {
            byte[] png = imageGenerator.generate(job.mergedJpeg(), job.prompt());
            ImageProcessor.Panels panels = imageProcessor.splitPanels(png);

            String folder = uploadProperties.keyPrefix() + "/webtoon-result/" + job.userId() + "/"
                    + job.generationId() + "/";
            String mergedKey = folder + "merged.png";
            upload(mergedKey, png, uploaded);
            List<String> cutKeys = new ArrayList<>();
            for (int i = 0; i < panels.cuts().size(); i++) {
                String cutKey = folder + "cut-" + (i + 1) + ".png";
                upload(cutKey, panels.cuts().get(i), uploaded);
                cutKeys.add(cutKey);
            }

            Boolean saved = transaction.execute(status -> {
                WebtoonGeneration generation = generationRepository.findByIdForUpdate(job.generationId()).orElse(null);
                if (generation == null || !generation.isProcessing()) {
                    return false;   // 그 사이 중단(취소)된 건
                }
                generation.markSucceeded(mergedKey, cutKeys);
                return true;
            });
            if (!Boolean.TRUE.equals(saved)) {
                log.info("중단된 생성 건의 결과를 버립니다. generationId={}", job.generationId());
                deleteQuietly(uploaded);
            }
        } catch (AiCallException e) {
            log.warn("이미지 생성 실패 generationId={} status={} rejected={} : {}",
                    job.generationId(), e.getStatus(), e.isContentRejected(), e.getMessage());
            fail(job, e.isContentRejected() ? MESSAGE_REJECTED : MESSAGE_FAILED);
            deleteQuietly(uploaded);
        } catch (Exception e) {
            log.error("만화 생성 처리 중 오류 generationId={}", job.generationId(), e);
            fail(job, MESSAGE_FAILED);
            deleteQuietly(uploaded);
        } finally {
            calling.remove(job.generationId());
        }
    }

    private void upload(String key, byte[] content, List<String> uploaded) {
        storageService.put(key, content, "image/png");
        uploaded.add(key);
    }

    private void fail(Job job, String message) {
        try {
            transaction.executeWithoutResult(status -> generationRepository.findByIdForUpdate(job.generationId())
                    .filter(WebtoonGeneration::isProcessing)
                    .ifPresent(generation -> generation.markFailed(message)));
        } catch (RuntimeException e) {
            log.error("생성 실패 상태를 저장하지 못했습니다. generationId={}", job.generationId(), e);
        }
    }

    private void deleteQuietly(List<String> keys) {
        for (String key : keys) {
            try {
                storageService.delete(key);
            } catch (RuntimeException e) {
                log.warn("결과 파일 정리 실패 key={}", key);
            }
        }
    }
}
