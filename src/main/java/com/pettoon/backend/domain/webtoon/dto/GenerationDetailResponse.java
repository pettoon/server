package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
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
        @Schema(description = "생성 건 ID", example = "28")
        Long generationId,

        @Schema(description = "PROCESSING, SUCCEEDED, FAILED, CANCELED", example = "SUCCEEDED")
        String status,

        @Schema(description = "PROCESSING일 때만. FACE_ANALYZED, GENERATING, ALMOST_DONE", example = "GENERATING", nullable = true)
        String stage,

        @Schema(description = "W-04 입력란에 채울 상황 설명", example = "산책 가고 싶어요", nullable = true)
        String prompt,

        @Schema(description = "SUCCEEDED일 때만 컷 1~3 이미지 임시 주소", example = "[\"https://.../cut-1.png\", \"https://.../cut-2.png\", \"https://.../cut-3.png\"]")
        List<String> cuts,

        @Schema(description = "FAILED일 때 보여 줄 문구", example = "만화를 만들지 못했어요. 잠시 후 다시 시도해주세요.", nullable = true)
        String errorMessage,

        @Schema(description = "CREATE(처음 생성), REVISION(컷 수정)", example = "CREATE")
        String kind,

        @Schema(description = "수정 건이면 원래 생성 건 ID", example = "28", nullable = true)
        Long parentGenerationId,

        @Schema(description = "수정 건이면 고친 컷 번호(1~3)", example = "2", nullable = true)
        Integer targetCut,

        @Schema(description = "수정 건이면 고치기 전 컷 임시 주소(수정 후를 적용한 뒤에는 null)", example = "https://.../cut-2.png", nullable = true)
        String beforeCut,

        @Schema(description = "처음 생성 건이 SUCCEEDED일 때 원본 사진 3장 임시 주소(컷 순서)")
        List<String> sourceImageUrls
) {
}
