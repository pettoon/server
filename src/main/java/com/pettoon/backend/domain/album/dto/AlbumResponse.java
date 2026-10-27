package com.pettoon.backend.domain.album.dto;

/**
 * @param coverImageUrl 앨범에 설정한 커버. 없으면 담긴 만화 중 가장 최근 만화의 이미지, 담긴 만화도 없으면 null
 * @param count         앨범에 담긴 만화 수
 */
public record AlbumResponse(
        Long id,
        String name,
        String coverImageUrl,
        long count
) {
}
