package com.pettoon.backend.domain.webtoon.dto;

import java.util.List;

/**
 * @param nextCursor 다음 페이지를 읽을 커서(마지막 항목의 기록 날짜). 더 없으면 null
 * @param totalCount 조건(범위, 앨범)에 맞는 전체 만화 수
 */
public record GalleryResponse(
        List<GalleryItemResponse> items,
        String nextCursor,
        long totalCount
) {
}
