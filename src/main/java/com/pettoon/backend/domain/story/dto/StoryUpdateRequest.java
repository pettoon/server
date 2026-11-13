
package com.pettoon.backend.domain.story.dto;

import com.pettoon.backend.domain.story.entity.StoryVisibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "스토리 수정 요청")
public record StoryUpdateRequest(

        @Schema(
                description = "수정할 스토리 내용 (최대 100자)",
                example = "오늘은 초코랑 공원에서 즐겁게 놀았어요!"
        )
        @Size(max = 100)
        String content,

        @Schema(
                description = "수정할 공개 범위 (PUBLIC, FRIENDS)",
                example = "FRIENDS"
        )
        StoryVisibility visibility,

        @Schema(
                description = "원본 사진 비공개 여부 (true: 비공개, false: 공개, 생략 시 기존 설정 유지)",
                example = "true"
        )
        Boolean sourceImagesPrivate

) {
}
