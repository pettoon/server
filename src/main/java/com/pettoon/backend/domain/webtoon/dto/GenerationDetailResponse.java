package com.pettoon.backend.domain.webtoon.dto;

import java.util.List;

/**
 * @param status             PROCESSING, SUCCEEDED, FAILED, CANCELED
 * @param stage              PROCESSING일 때만. 진행 문구용 추정 값: FACE_ANALYZED → GENERATING → ALMOST_DONE (경과 시간 기준)
 * @param prompt             W-04 입력란에 채울 상황 설명. 없으면 null
 * @param cuts               SUCCEEDED일 때만 컷 1~3의 읽기용 임시 주소. 아니면 빈 목록
 * @param errorMessage       FAILED일 때 사용자에게 보여줄 문구
 * @param kind               CREATE(처음 생성), REVISION(컷 수정)
 * @param parentGenerationId 수정 건이면 원래 생성 건 ID. 아니면 null
 * @param targetCut          수정 건이면 고친 컷 번호(1~3). 아니면 null
 * @param beforeCut          수정 건이면 고치기 전 컷의 임시 주소(결과 확인 화면의 `수정 전`). 수정 후를 골라 적용했거나
 *                           수정 건이 아니면 null
 * @param sourceImageUrls    처음 생성 건이 SUCCEEDED일 때만 만들 때 올린 원본 사진 3장의 임시 주소(컷 순서).
 *                           `원본 이미지 변경 후 수정`의 이미지 선택 화면용. 그 밖에는 빈 목록
 */
public record GenerationDetailResponse(
        Long generationId,
        String status,
        String stage,
        String prompt,
        List<String> cuts,
        String errorMessage,
        String kind,
        Long parentGenerationId,
        Integer targetCut,
        String beforeCut,
        List<String> sourceImageUrls
) {
}
