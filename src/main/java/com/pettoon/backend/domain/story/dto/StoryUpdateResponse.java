
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "스토리 수정 응답")
public record StoryUpdateResponse(

        @Schema(description = "스토리 ID", example = "25")
        Long storyId,

        @Schema(description = "웹툰 ID", example = "15")
        Long webtoonId,

        @Schema(description = "웹툰 이미지 URL",
                example = "https://example.com/webtoon.jpg")
        String imageUrl,

        @Schema(description = "원본 사진 URL 목록")
        List<String> sourceImageUrls,

        @Schema(description = "스토리 내용",
                example = "오늘은 새로운 웹툰으로 수정했어요!")
        String content,

        @Schema(description = "공개 범위", example = "FRIENDS")
        String visibility,

        @Schema(description = "스토리 수정 일시",
                example = "2026-10-23T18:00:00")
        String updatedAt
) {
}
