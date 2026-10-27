package com.pettoon.backend.domain.webtoon.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param prompt          상황 설명. 생략하거나 비워도 된다.
 * @param style           그림체 코드(WEBTOON_STYLE). 서버는 값을 검증하지 않고, 모르는 값은 기본 그림체로 만든다.
 * @param sourceImageKeys B-2로 받은 WEBTOON_SOURCE fileKey 3개. 위에서부터 컷 1, 2, 3의 원본 사진
 */
public record GenerationCreateRequest(
        @Size(max = 100, message = "상황 설명은 100자 이하여야 합니다.")
        String prompt,

        @NotBlank(message = "그림체는 필수입니다.")
        @Size(max = 30, message = "그림체는 30자 이하여야 합니다.")
        String style,

        @NotNull(message = "사진 3장이 필요합니다.")
        @Size(min = 3, max = 3, message = "사진은 3장이어야 합니다.")
        List<@NotBlank(message = "사진 정보가 비어 있습니다.") String> sourceImageKeys
) {
}
