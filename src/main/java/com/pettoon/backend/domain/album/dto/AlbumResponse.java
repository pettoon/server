package com.pettoon.backend.domain.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param coverImageUrl 앨범에 설정한 커버. 없으면 담긴 만화 중 가장 최근 만화의 이미지, 담긴 만화도 없으면 null
 * @param count         앨범에 담긴 만화 수
 */
public record AlbumResponse(
        @Schema(description = "앨범 ID", example = "3")
        Long id,

        @Schema(description = "앨범 이름", example = "여름 산책")
        String name,

        @Schema(description = "커버 이미지 임시 주소. 담긴 만화가 없으면 null", example = "https://example.com/cover.png", nullable = true)
        String coverImageUrl,

        @Schema(description = "앨범에 담긴 만화 수", example = "8")
        long count
) {
}
