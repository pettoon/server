package com.pettoon.backend.domain.webtoon.dto;

import java.util.List;

/**
 * @param status       PROCESSING, SUCCEEDED, FAILED, CANCELED
 * @param stage        PROCESSING일 때만. 진행 문구용 추정 값: FACE_ANALYZED → GENERATING → ALMOST_DONE (경과 시간 기준)
 * @param prompt       W-04 입력란에 채울 상황 설명. 없으면 null
 * @param cuts         SUCCEEDED일 때만 컷 1~3의 읽기용 임시 주소. 아니면 빈 목록
 * @param errorMessage FAILED일 때 사용자에게 보여줄 문구
 */
public record GenerationDetailResponse(
        Long generationId,
        String status,
        String stage,
        String prompt,
        List<String> cuts,
        String errorMessage
) {
}
