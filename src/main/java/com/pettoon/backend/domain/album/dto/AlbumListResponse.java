package com.pettoon.backend.domain.album.dto;

import java.util.List;

/**
 * @param totalCount    내 전체 만화 수
 * @param favoriteCount 즐겨찾기한 만화 수 (앨범이 아니라 즐겨찾기 집계)
 * @param albums        최근에 만든 앨범부터
 */
public record AlbumListResponse(
        long totalCount,
        long favoriteCount,
        List<AlbumResponse> albums
) {
}
