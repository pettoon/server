package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** 그 날짜에 만화가 없으면 webtoon이 null이다 */
public record WebtoonByDateResponse(
        @Schema(description = "그 날짜의 만화. 없으면 null", nullable = true)
        WebtoonItemResponse webtoon
) {
}
