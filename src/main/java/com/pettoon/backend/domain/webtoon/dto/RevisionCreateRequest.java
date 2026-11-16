package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param revisionType 수정 유형
 * @param cutIndex     다시 만들 컷 번호(1~3). 원본 이미지 변경 수정이면 고른 원본 사진에 해당하는 컷
 * @param prompt       어떻게 고칠지 한 줄 설명(최대 100자). COMPLETED_RESULT는 필수이고, SOURCE_IMAGE는 사진만 바꿔
 *                     다시 그리는 경우가 있어 비워도 된다. (유형별 필수 검사는 RevisionService)
 * @param sourceImageKey 원본 이미지 변경 수정에서 새로 올린 사진의 fileKey(B-2, WEBTOON_SOURCE). 없으면 만화를 만들 때 올린
 *                       그 컷의 원본 사진을 쓴다. 수정 후(E-2)를 고르면 그 컷의 원본 사진이 이 사진으로 바뀐다.
 */
public record RevisionCreateRequest(
        @Schema(description = "SOURCE_IMAGE(원본 이미지 변경 후 수정) 또는 COMPLETED_RESULT(완성된 결과에서 수정)", example = "SOURCE_IMAGE")
        @NotNull(message = "revisionType은 필수입니다.")
        RevisionType revisionType,

        @Schema(description = "다시 만들 컷 번호(1~3)", example = "2")
        @NotNull(message = "cutIndex는 필수입니다.")
        @Min(value = 1, message = "cutIndex는 1~3이어야 합니다.")
        @Max(value = 3, message = "cutIndex는 1~3이어야 합니다.")
        Integer cutIndex,

        @Schema(description = "어떻게 고칠지 설명(최대 100자). COMPLETED_RESULT는 필수, SOURCE_IMAGE는 비워도 됨(사진만 바꿔 다시 그림)",
                example = "창밖을 보고 있어요", nullable = true)
        @Size(max = 100, message = "수정 내용은 100자 이하여야 합니다.")
        String prompt,

        @Schema(description = "새로 올린 사진의 fileKey. SOURCE_IMAGE(원본 이미지 변경 후 수정)일 때만 보낼 수 있고, "
                + "POST /api/files/presigned-url(purpose=WEBTOON_SOURCE)로 받은 값. 생략하면 만화를 만들 때 올린 원본 사진을 씀",
                example = "dev/webtoon-source/2/a1b2.jpg", nullable = true)
        @Size(max = 300, message = "사진 정보가 올바르지 않습니다.")
        String sourceImageKey
) {
}
