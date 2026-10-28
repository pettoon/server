package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.dto.GenerationDetailResponse;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** D-2 생성 상태 조회. 앱이 폴링해서 생성 중 화면의 문구와 결과(컷 3장)를 받는다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GenerationQueryService {

    static final String STAGE_FACE_ANALYZED = "FACE_ANALYZED";
    static final String STAGE_GENERATING = "GENERATING";
    static final String STAGE_ALMOST_DONE = "ALMOST_DONE";

    /** 사진 분석(판별)은 요청을 받을 때 이미 끝났다. 이후 생성 호출이 10~17초 걸린 테스트 결과로 문구를 나눈다. */
    private static final Duration GENERATING_AFTER = Duration.ofSeconds(5);
    private static final Duration ALMOST_DONE_AFTER = Duration.ofSeconds(18);

    private final WebtoonGenerationRepository generationRepository;
    private final StorageService storageService;
    private final Clock clock;

    public GenerationDetailResponse getDetail(Long userId, Long generationId) {
        WebtoonGeneration generation = generationRepository.findByIdAndUser_Id(generationId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));

        String status = generation.getStatus();
        List<String> cuts = WebtoonGeneration.SUCCEEDED.equals(status) && generation.getResultCutImageUrls() != null
                ? generation.getResultCutImageUrls().stream().map(storageService::presignGet).toList()
                : List.of();
        String errorMessage = WebtoonGeneration.FAILED.equals(status) ? generation.getErrorMessage() : null;

        return new GenerationDetailResponse(generation.getId(), status, stageOf(generation), generation.getPrompt(),
                cuts, errorMessage);
    }

    /** 처리 중일 때만, 이미지 생성을 시작한 뒤 흐른 시간으로 진행 단계를 추정한다. 저장하는 값이 아니다. */
    private String stageOf(WebtoonGeneration generation) {
        if (!generation.isProcessing()) {
            return null;
        }
        LocalDateTime requestedAt = generation.getAiRequestedAt();
        if (requestedAt == null) {
            return STAGE_FACE_ANALYZED;
        }
        Duration elapsed = Duration.between(requestedAt, LocalDateTime.now(clock));
        if (elapsed.compareTo(ALMOST_DONE_AFTER) >= 0) {
            return STAGE_ALMOST_DONE;
        }
        return elapsed.compareTo(GENERATING_AFTER) >= 0 ? STAGE_GENERATING : STAGE_FACE_ANALYZED;
    }
}
