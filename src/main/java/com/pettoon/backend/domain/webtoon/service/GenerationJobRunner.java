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
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 만화 생성(D-1)과 컷 수정(E-1)의 비동기 구간: 이미지 생성 호출 → 컷 정리 → S3 업로드 → 결과 저장.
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

    /**
     * 컷 수정 작업에 필요한 값. 부모 생성 건의 완성된 이미지와 컷, (원본 이미지 변경 수정이면) 그 컷의 원본 사진 키를 쓴다.
     *
     * @param sourceKey 그 컷의 원본 사진 S3 키. 완성된 결과에서 수정이면 null
     */
    public record RevisionJob(Long generationId, Long userId, String parentMergedKey, List<String> parentCutKeys,
                              String sourceKey, int cutIndex, String prompt) {
    }

    /** 처리 결과: 이어 붙인 3컷 합성 이미지와 컷 이미지들(모두 PNG) */
    private record Result(byte[] merged, List<byte[]> cuts) {
    }

    /** 컷 수정에 함께 보내는 원본 사진 크기. D-1과 같은 2:1 */
    private static final int SOURCE_PHOTO_WIDTH = 768;
    private static final int SOURCE_PHOTO_HEIGHT = 384;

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

    /** 컷 수정 작업을 예약한다. 대기열이 가득 차면 RejectedExecutionException. */
    public void submitRevision(RevisionJob job) throws RejectedExecutionException {
        executor.execute(() -> runRevision(job));
    }

    /** 이미지 생성 API를 호출 중인(호출을 시작했고 아직 끝나지 않은) 생성 건. 서버 한 대 기준의 메모리 값이다. */
    public boolean isCalling(Long generationId) {
        return calling.contains(generationId);
    }

    void run(Job job) {
        process(job.generationId(), job.userId(), () -> {
            byte[] png = imageGenerator.generate(job.mergedJpeg(), job.prompt());
            return new Result(png, imageProcessor.splitPanels(png).cuts());
        });
    }

    /**
     * 완성된 3컷 이미지(와 원본 사진)를 보내 그 컷만 다시 그리게 하고, 결과에서 그 컷만 가져와 기존 컷과 교체한다.
     * 다른 컷은 AI가 다시 그린 것을 쓰지 않고 부모의 컷 파일을 그대로 쓴다. 교체한 컷으로 합성 이미지를 다시 만든다.
     */
    void runRevision(RevisionJob job) {
        process(job.generationId(), job.userId(), () -> {
            byte[] parentMerged = storageService.get(job.parentMergedKey());
            List<ImageGenerator.EditImage> images = new ArrayList<>();
            images.add(new ImageGenerator.EditImage("webtoon.png", "image/png", parentMerged));
            if (job.sourceKey() != null) {
                byte[] photo = imageProcessor.toJpeg(imageProcessor.toPanel(
                        storageService.get(job.sourceKey()), SOURCE_PHOTO_WIDTH, SOURCE_PHOTO_HEIGHT));
                images.add(new ImageGenerator.EditImage("photo.jpg", "image/jpeg", photo));
            }

            byte[] edited = imageGenerator.edit(images, job.prompt());
            ImageProcessor.Panels editedPanels = imageProcessor.splitPanels(edited);
            int gap = imageProcessor.splitPanels(parentMerged).gap();

            List<byte[]> cuts = new ArrayList<>();
            for (int i = 0; i < job.parentCutKeys().size(); i++) {
                cuts.add(i == job.cutIndex() - 1
                        ? editedPanels.cuts().get(i)
                        : storageService.get(job.parentCutKeys().get(i)));
            }
            return new Result(imageProcessor.stack(cuts, gap), cuts);
        });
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

    private void process(Long generationId, Long userId, Supplier<Result> produce) {
        try {
            if (!beginCall(generationId)) {
                log.info("호출 전에 중단된 생성 건이라 이미지 생성을 하지 않습니다. generationId={}", generationId);
                return;
            }
        } catch (RuntimeException e) {
            log.error("생성 시작 확인 중 오류 generationId={}", generationId, e);
            fail(generationId, MESSAGE_FAILED);
            return;
        }
        List<String> uploaded = new ArrayList<>();
        try {
            Result result = produce.get();

            String folder = uploadProperties.keyPrefix() + "/webtoon-result/" + userId + "/" + generationId + "/";
            String mergedKey = folder + "merged.png";
            upload(mergedKey, result.merged(), uploaded);
            List<String> cutKeys = new ArrayList<>();
            for (int i = 0; i < result.cuts().size(); i++) {
                String cutKey = folder + "cut-" + (i + 1) + ".png";
                upload(cutKey, result.cuts().get(i), uploaded);
                cutKeys.add(cutKey);
            }

            Boolean saved = transaction.execute(status -> {
                WebtoonGeneration generation = generationRepository.findByIdForUpdate(generationId).orElse(null);
                if (generation == null || !generation.isProcessing()) {
                    return false;   // 그 사이 중단(취소)된 건
                }
                generation.markSucceeded(mergedKey, cutKeys);
                return true;
            });
            if (!Boolean.TRUE.equals(saved)) {
                log.info("중단된 생성 건의 결과를 버립니다. generationId={}", generationId);
                deleteQuietly(uploaded);
            }
        } catch (AiCallException e) {
            log.warn("이미지 생성 실패 generationId={} status={} rejected={} : {}",
                    generationId, e.getStatus(), e.isContentRejected(), e.getMessage());
            fail(generationId, e.isContentRejected() ? MESSAGE_REJECTED : MESSAGE_FAILED);
            deleteQuietly(uploaded);
        } catch (Exception e) {
            log.error("만화 생성 처리 중 오류 generationId={}", generationId, e);
            fail(generationId, MESSAGE_FAILED);
            deleteQuietly(uploaded);
        } finally {
            calling.remove(generationId);
        }
    }

    private void upload(String key, byte[] content, List<String> uploaded) {
        storageService.put(key, content, "image/png");
        uploaded.add(key);
    }

    private void fail(Long generationId, String message) {
        try {
            transaction.executeWithoutResult(status -> generationRepository.findByIdForUpdate(generationId)
                    .filter(WebtoonGeneration::isProcessing)
                    .ifPresent(generation -> generation.markFailed(message)));
        } catch (RuntimeException e) {
            log.error("생성 실패 상태를 저장하지 못했습니다. generationId={}", generationId, e);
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
