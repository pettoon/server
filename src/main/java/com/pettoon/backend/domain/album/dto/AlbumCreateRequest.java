package com.pettoon.backend.domain.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param webtoonIds 처음에 담을 내 만화. 생략하거나 비워도 된다.
 */
public record AlbumCreateRequest(
        @Schema(description = "앨범 이름(최대 100자)", example = "여름 산책")
        @NotBlank(message = "앨범 이름은 필수입니다.")
        @Size(max = 100, message = "앨범 이름은 100자 이하여야 합니다.")
        String name,

        @Schema(description = "처음에 담을 내 만화 ID(최대 500개). 생략해도 됨", example = "[15, 16]", nullable = true)
        @Size(max = 500, message = "한 번에 담을 수 있는 만화는 최대 500개입니다.")
        List<Long> webtoonIds
) {
}
