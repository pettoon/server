package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.dto.GenerationStatusResponse;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * D-3 생성 중단. 이미지 생성 API를 아직 호출하지 않은 건은 한도에서 빼고, 이미 호출 중이면 한도에 남긴다.
 * (호출 전에 끝난 건은 세지 않는다는 한도 규칙)
 */
@Service
@RequiredArgsConstructor
public class GenerationCancelService {

    private final WebtoonGenerationRepository generationRepository;
    private final GenerationJobRunner jobRunner;

    @Transactional
    public GenerationStatusResponse cancel(Long userId, Long generationId) {
        WebtoonGeneration generation = generationRepository.findByIdAndUserIdForUpdate(generationId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));

        if (generation.isCanceled()) {
            return new GenerationStatusResponse(generation.getId(), generation.getStatus());
        }
        if (!generation.isProcessing()) {
            throw new CustomException(CustomErrorCode.GENERATION_NOT_CANCELABLE);
        }

        generation.markCanceled();
        if (!jobRunner.isCalling(generationId)) {
            generation.clearAiRequest();
            if (generation.isRevision()) {
                // 호출 전에 중단한 수정은 수정 기회(생성 건당 1회)도 쓰지 않은 것이라, 다시 할 수 있게 행을 지운다.
                generationRepository.delete(generation);
            }
        }
        return new GenerationStatusResponse(generation.getId(), WebtoonGeneration.CANCELED);
    }
}
