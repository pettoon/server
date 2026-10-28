package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "스토리 상세 응답. 스토리 수정 화면(스토리 작성 5)을 채울 때 쓴다. 지금은 내 스토리만 조회한다.")
public record StoryDetailResponse(

        @Schema(description = "스토리 ID", example = "25")
        Long storyId,

        @Schema(description = "연결된 웹툰 ID", example = "12")
        Long webtoonId,

        @Schema(description = "웹툰 이미지 URL(임시 주소)", example = "https://example.com/webtoon.jpg")
        String imageUrl,

        @Schema(description = "원본 사진 URL 목록(임시 주소, 최대 3)")
        List<String> originalImageUrls,

        @Schema(description = "스토리 내용", example = "오늘 초코랑 공원에서 신나게 놀았어요!")
        String content,

        @Schema(description = "공개 범위 (PUBLIC, FRIENDS)", example = "PUBLIC")
        String visibility,

        @Schema(description = "스토리 작성 일시", example = "2026-10-23T17:30:00")
        String createdAt,

        @Schema(description = "스토리 수정 일시", example = "2026-10-23T18:00:00")
        String updatedAt
) {
}
