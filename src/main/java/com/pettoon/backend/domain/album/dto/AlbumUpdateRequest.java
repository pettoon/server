package com.pettoon.backend.domain.album.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 보낸 항목만 바꿉니다. 둘 다 생략하면 400입니다.
 */
public record AlbumUpdateRequest(
        @Schema(description = "바꿀 앨범 이름(최대 100자). 생략하면 이름은 그대로", example = "가을 산책", nullable = true)
        @Pattern(regexp = ".*\\S.*", message = "앨범 이름은 비워 둘 수 없습니다.")
        @Size(max = 100, message = "앨범 이름은 100자 이하여야 합니다.")
        String name,

        @Schema(description = "표지로 지정할 만화 ID. 이 앨범에 담긴 만화여야 함. 생략하면 표지는 그대로",
                example = "42", nullable = true)
        Long coverWebtoonId
) {
}
