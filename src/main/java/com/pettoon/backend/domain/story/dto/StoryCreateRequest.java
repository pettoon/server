
package com.pettoon.backend.domain.story.dto;

import com.pettoon.backend.domain.story.entity.StoryVisibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "스토리 등록 요청")
public record StoryCreateRequest(

        @NotNull(message = "웹툰 ID는 필수입니다.")
        @Schema(description = "연결할 웹툰 ID",
                example = "12",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Long webtoonId,

        @Size(max = 100, message = "스토리 내용은 최대 100자까지 입력할 수 있습니다.")
        @Schema(description = "스토리 내용 (최대 100자)",
                example = "오늘 초코랑 공원에서 신나게 놀았어요!")
        String content,

        @NotNull(message = "공개 범위는 필수입니다.")
        @Schema(description = "공개 범위 (PUBLIC, FRIENDS)",
                example = "PUBLIC",
                requiredMode = Schema.RequiredMode.REQUIRED)
        StoryVisibility visibility,

        @Schema(description = "원본 사진 비공개 여부 (true: 비공개, false: 공개, 생략 시 공개)",
                example = "false",
                defaultValue = "false")
        Boolean sourceImagesPrivate

) {
}
