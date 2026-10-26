
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "스토리 등록 요청")
public record StoryCreateRequest(

        @Schema(description = "연결할 웹툰 ID",
                example = "12",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Long webtoonId,

        @Schema(description = "원본 사진 URL 목록",
                example = "[\"https://example.com/photo1.jpg\", \"https://example.com/photo2.jpg\"]")
        List<String> sourceImageUrls,

        @Schema(description = "스토리 내용",
                example = "오늘 초코랑 공원에서 신나게 놀았어요!")
        String content,

        @Schema(description = "공개 범위 (PUBLIC, FRIENDS)",
                example = "PUBLIC",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String visibility
) {
}
