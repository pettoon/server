package com.pettoon.backend.domain.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * @param totalCount    내 전체 만화 수
 * @param favoriteCount 즐겨찾기한 만화 수 (앨범이 아니라 즐겨찾기 집계)
 * @param albums        최근에 만든 앨범부터
 */
public record AlbumListResponse(
        @Schema(description = "내 전체 만화 수", example = "124")
        long totalCount,

        @Schema(description = "즐겨찾기한 만화 수", example = "12")
        long favoriteCount,

        @Schema(description = "앨범 목록(최근에 만든 순)")
        List<AlbumResponse> albums
) {
}
