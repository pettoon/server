package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * @param tags     해시태그 코드(WEBTOON_TAG)
 * @param tagNames 화면에 보여 줄 해시태그 이름. tags와 같은 순서
 */
public record GalleryItemResponse(
        @Schema(description = "만화 ID", example = "16")
        Long id,

        @Schema(description = "3컷 합성 이미지 임시 주소", example = "https://example.com/merged.png")
        String thumbnailUrl,

        @Schema(description = "기록 날짜", example = "2026-10-15")
        LocalDate recordDate,

        @Schema(description = "해시태그 코드", example = "[\"WALK\", \"HANGANG\"]")
        List<String> tags,

        @Schema(description = "화면에 보여 줄 해시태그 이름. tags와 같은 순서", example = "[\"산책\", \"한강\"]")
        List<String> tagNames,

        @Schema(description = "즐겨찾기 여부", example = "true")
        boolean isFavorite
) {
}
