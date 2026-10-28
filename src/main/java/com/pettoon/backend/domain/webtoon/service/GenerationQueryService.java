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

        WebtoonGeneration parent = generation.getParent();
        return new GenerationDetailResponse(generation.getId(), status, stageOf(generation), generation.getPrompt(),
                cuts, errorMessage, generation.getKind(), parent == null ? null : parent.getId(),
                generation.getTargetCut(), beforeCutOf(generation), sourceImagesOf(generation));
    }

    /**
     * 처음 생성 건이 완성됐을 때만 원본 사진의 임시 주소. 저장 전 수정(`원본 이미지 변경 후 수정`)의 이미지 선택 화면을
     * 앱을 다시 연 뒤에도 그릴 수 있게 한다. 만화를 지워 파일 참조가 비워졌으면 빈 목록이다.
     */
    private List<String> sourceImagesOf(WebtoonGeneration generation) {
        if (generation.isRevision() || !WebtoonGeneration.SUCCEEDED.equals(generation.getStatus())
                || generation.getSourceImageUrls() == null) {
            return List.of();
        }
        return generation.getSourceImageUrls().stream().map(storageService::presignGet).toList();
    }

    /**
     * 수정 건이면 고치기 전 컷(원래 생성 건의 같은 컷)의 임시 주소. 결과 확인 화면의 `수정 전`에 쓴다.
     * 수정 후를 골라(E-2 AFTER) 원래 건이 수정본 파일을 가리키게 되면 옛 컷 파일은 지워졌으므로 null이다.
     */
    private String beforeCutOf(WebtoonGeneration generation) {
        WebtoonGeneration parent = generation.getParent();
        Integer targetCut = generation.getTargetCut();
        if (!generation.isRevision() || parent == null || targetCut == null) {
            return null;
        }
        List<String> parentCuts = parent.getResultCutImageUrls();
        int index = targetCut - 1;
        if (parentCuts == null || index < 0 || index >= parentCuts.size()) {
            return null;
        }
        String before = parentCuts.get(index);
        List<String> revisedCuts = generation.getResultCutImageUrls();
        boolean applied = revisedCuts != null && index < revisedCuts.size() && before.equals(revisedCuts.get(index));
        return applied ? null : storageService.presignGet(before);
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
