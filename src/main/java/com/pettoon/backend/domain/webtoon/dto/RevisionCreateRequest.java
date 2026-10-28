package com.pettoon.backend.domain.webtoon.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param revisionType 수정 유형
 * @param cutIndex     다시 만들 컷 번호(1~3). 원본 이미지 변경 수정이면 고른 원본 사진에 해당하는 컷
 * @param prompt       어떻게 고칠지 한 줄 설명(최대 100자). 최종 UI에서 입력 전에는 `다음`이 비활성이라 필수로 본다.
 */
public record RevisionCreateRequest(
        @NotNull(message = "revisionType은 필수입니다.")
        RevisionType revisionType,

        @NotNull(message = "cutIndex는 필수입니다.")
        @Min(value = 1, message = "cutIndex는 1~3이어야 합니다.")
        @Max(value = 3, message = "cutIndex는 1~3이어야 합니다.")
        Integer cutIndex,

        @NotBlank(message = "수정 내용은 필수입니다.")
        @Size(max = 100, message = "수정 내용은 100자 이하여야 합니다.")
        String prompt
) {
}
