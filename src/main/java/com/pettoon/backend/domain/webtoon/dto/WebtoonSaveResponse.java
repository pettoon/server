package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * @param hashtags     해시태그 코드(WEBTOON_TAG)
 * @param hashtagNames 화면에 보여 줄 해시태그 이름. hashtags와 같은 순서
 */
public record WebtoonSaveResponse(
        @Schema(description = "만화 ID", example = "16")
        Long id,

        @Schema(description = "생성 건 ID", example = "28")
        Long generationId,

        @Schema(description = "3컷 합성 이미지 임시 주소", example = "https://example.com/merged.png")
        String imageUrl,

        @Schema(description = "일기 글", example = "오늘은 한강에서 산책했어요")
        String content,

        @Schema(description = "해시태그 코드", example = "[\"WALK\", \"HANGANG\"]")
        List<String> hashtags,

        @Schema(description = "화면에 보여 줄 해시태그 이름. hashtags와 같은 순서", example = "[\"산책\", \"한강\"]")
        List<String> hashtagNames,

        @Schema(description = "기록 날짜", example = "2026-10-29")
        LocalDate recordDate,

        @Schema(description = "즐겨찾기 여부", example = "false")
        boolean isFavorite
) {
}
