package com.pettoon.backend.domain.webtoon.dto;

/** 그 날짜에 만화가 없으면 webtoon이 null이다 */
public record WebtoonByDateResponse(
        WebtoonItemResponse webtoon
) {
}
