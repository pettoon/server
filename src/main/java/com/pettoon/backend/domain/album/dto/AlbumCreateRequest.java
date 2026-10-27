package com.pettoon.backend.domain.album.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param webtoonIds 처음에 담을 내 만화. 생략하거나 비워도 된다.
 */
public record AlbumCreateRequest(
        @NotBlank(message = "앨범 이름은 필수입니다.")
        @Size(max = 100, message = "앨범 이름은 100자 이하여야 합니다.")
        String name,

        @Size(max = 500, message = "한 번에 담을 수 있는 만화는 최대 500개입니다.")
        List<Long> webtoonIds
) {
}
