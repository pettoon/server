package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param prompt           상황 설명. 생략하거나 비워도 된다.
 * @param style            그림체 코드(WEBTOON_STYLE). 서버는 값을 검증하지 않고, 모르는 값은 기본 그림체로 만든다.
 * @param sourceImageKeys  B-2로 받은 WEBTOON_SOURCE fileKey 3개. 위에서부터 컷 1, 2, 3의 원본 사진
 * @param replaceWebtoonId 웹툰 상세의 재생성일 때 바꿀 만화 ID. 그 만화의 기록 날짜로 만든다. 생략하면 오늘.
 *                         기존 만화는 D-4에서 replaceExisting=true로 저장할 때 지운다.
 * @param testPrompt       디자인 시험용 그림체 문구. 값이 있으면 공통코드의 그림체 문구 대신 쓴다. 3컷 배치 지시와 상황 설명은 그대로 붙는다.
 */
public record GenerationCreateRequest(
        @Schema(description = "반려동물이 무엇을 하고 있나요? 입력 내용(최대 100자). 생략해도 됨", example = "산책 가고 싶어요", nullable = true)
        @Size(max = 100, message = "상황 설명은 100자 이하여야 합니다.")
        String prompt,

        @Schema(description = "그림체 코드(WEBTOON_STYLE: LINE_ART, FLAT_COLOR, ANTHROPOMORPHIC)", example = "LINE_ART")
        @NotBlank(message = "그림체는 필수입니다.")
        @Size(max = 30, message = "그림체는 30자 이하여야 합니다.")
        String style,

        @Schema(description = "POST /api/files/presigned-url(purpose=WEBTOON_SOURCE)로 받은 fileKey 3개. 위에서부터 컷 1, 2, 3의 사진", example = "[\"dev/webtoon-source/2/a1b2.png\", \"dev/webtoon-source/2/c3d4.png\", \"dev/webtoon-source/2/e5f6.png\"]")
        @NotNull(message = "사진 3장이 필요합니다.")
        @Size(min = 3, max = 3, message = "사진은 3장이어야 합니다.")
        List<@NotBlank(message = "사진 정보가 비어 있습니다.") String> sourceImageKeys,

        @Schema(description = "웹툰 상세의 재생성일 때 바꿀 만화 ID. 그 만화의 기록 날짜로 만들고, 생략하면 오늘 날짜", example = "15", nullable = true)
        @Positive(message = "replaceWebtoonId가 올바르지 않습니다.")
        Long replaceWebtoonId,

        @Schema(description = "디자인 시험용 그림체 문구(최대 8000자). 값이 있으면 서버의 그림체 문구(GET /api/common-codes의 "
                + "WEBTOON_STYLE optionValue) 대신 이 문구로 만든다. 3컷 배치 지시와 상황 설명(prompt)은 그대로 붙는다. "
                + "생략하거나 비우면 서버 문구를 쓴다",
                example = "Naive minimalist flat color illustration: no outlines, no shading.", nullable = true)
        @Size(max = 8000, message = "testPrompt는 8000자 이하여야 합니다.")
        String testPrompt
) {
}
