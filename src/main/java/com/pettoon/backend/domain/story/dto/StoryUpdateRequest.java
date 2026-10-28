
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "스토리 수정 요청")
public record StoryUpdateRequest(

        @Schema(description = "수정할 웹툰 ID", example = "15")
        Long webtoonId,

        @Schema(description = "수정할 원본 사진 URL 목록",
                example = "[\"https://example.com/photo1.jpg\"]")
        List<String> sourceImageUrls,

        @Schema(description = "수정할 스토리 내용",
                example = "오늘은 새로운 웹툰으로 수정했어요!")
        String content,

        @Schema(description = "수정할 공개 범위 (PUBLIC, FRIENDS)",
                example = "FRIENDS")
        String visibility
) {
}
