package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "스토리 여러 개 삭제 응답")
public record StoryBulkDeleteResponse(

        @Schema(description = "지운 스토리 수", example = "3")
        int deletedCount
) {
}
