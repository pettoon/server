package com.pettoon.backend.domain.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param webtoonIds 앨범에 담을 내 만화 전체. 이 목록으로 앨범의 만화를 통째로 바꾼다.
 */
public record AlbumWebtoonsRequest(
        @Schema(description = "앨범에 담을 내 만화 ID 전체(최대 500개). 이 목록으로 통째로 바꿈", example = "[15, 16, 17]")
        @NotNull(message = "만화 목록은 필수입니다.")
        @Size(max = 500, message = "앨범에 담을 수 있는 만화는 최대 500개입니다.")
        List<Long> webtoonIds
) {
}
