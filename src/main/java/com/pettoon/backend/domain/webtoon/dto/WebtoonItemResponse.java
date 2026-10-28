package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * 날짜별 조회(C-2)에서 내려주는 만화 한 건
 *
 * @param imageUrl 3컷 합성 이미지
 * @param cuts     컷 1~3 이미지. 홈·월별 캘린더는 컷을 따로 그린다
 * @param tags     해시태그 코드(WEBTOON_TAG)
 * @param tagNames 화면에 보여 줄 해시태그 이름. tags와 같은 순서
 */
public record WebtoonItemResponse(
        @Schema(description = "만화 ID", example = "16")
        Long id,

        @Schema(description = "3컷 합성 이미지 임시 주소", example = "https://example.com/merged.png")
        String imageUrl,

        @Schema(description = "컷 1~3 이미지 임시 주소. 홈·월별 캘린더가 컷을 따로 그림", example = "[\"https://example.com/cut-1.png\", \"https://example.com/cut-2.png\", \"https://example.com/cut-3.png\"]")
        List<String> cuts,

        @Schema(description = "일기 글", example = "오늘은 한강에서 산책했어요")
        String content,

        @Schema(description = "해시태그 코드", example = "[\"WALK\", \"HANGANG\"]")
        List<String> tags,

        @Schema(description = "화면에 보여 줄 해시태그 이름. tags와 같은 순서", example = "[\"산책\", \"한강\"]")
        List<String> tagNames,

        @Schema(description = "기록 날짜", example = "2026-10-29")
        LocalDate recordDate
) {
}
