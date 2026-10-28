package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * @param nextCursor 다음 페이지를 읽을 커서(마지막 항목의 기록 날짜). 더 없으면 null
 * @param totalCount 조건(범위, 앨범)에 맞는 전체 만화 수
 */
public record GalleryResponse(
        @Schema(description = "만화 목록(최신 날짜 순)")
        List<GalleryItemResponse> items,

        @Schema(description = "다음 페이지를 읽을 커서(마지막 항목의 기록 날짜). 더 없으면 null", example = "2026-10-10", nullable = true)
        String nextCursor,

        @Schema(description = "조건(범위, 앨범)에 맞는 전체 만화 수", example = "24")
        long totalCount
) {
}
