package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내 웹툰 목록 항목")
public record UserWebtoonItemResponse(

        @Schema(description = "웹툰 ID", example = "24")
        Long webtoonId,

        @Schema(
                description = "웹툰 이미지 URL",
                example = "https://example.com/webtoon.jpg"
        )
        String imageUrl,

        @Schema(description = "웹툰 제목", example = "초코랑 가을 산책")
        String title,

        @Schema(description = "웹툰 해시태그", example = "[\"산책\", \"가을\"]")
        List<String> hashtags,

        @Schema(
                description = "웹툰 생성 일시",
                example = "2026-10-24T15:30:00"
        )
        String createdAt
) {
}