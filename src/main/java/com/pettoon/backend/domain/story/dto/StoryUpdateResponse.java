
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 수정 응답")
public record StoryUpdateResponse(

        @Schema(description = "스토리 ID", example = "25")
        Long storyId,

        @Schema(description = "웹툰 ID", example = "15")
        Long webtoonId,

        @Schema(description = "웹툰 이미지 URL",
                example = "https://example.com/webtoon.jpg")
        String imageUrl,

        @Schema(description = "스토리 내용",
                example = "오늘은 초코랑 공원에서 놀았어요!")
        String content,

        @Schema(description = "공개 범위", example = "FRIENDS")
        String visibility,

        @Schema(description = "원본 사진 비공개 여부 (true: 비공개, false: 공개)",
                example = "true")
        Boolean sourceImagesPrivate,

        @Schema(description = "스토리 수정 일시",
                example = "2026-10-29T22:30:00")
        String updatedAt
) {
}
