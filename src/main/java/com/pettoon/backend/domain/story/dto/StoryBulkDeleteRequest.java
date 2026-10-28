package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "스토리 여러 개 삭제 요청 (스토리 관리의 선택 모드)")
public record StoryBulkDeleteRequest(

        @Schema(description = "지울 내 스토리 ID 목록(최대 100). 하나라도 내 스토리가 아니면 아무것도 지우지 않고 404",
                example = "[25, 26, 27]")
        @NotEmpty(message = "지울 스토리를 골라주세요.")
        @Size(max = 100, message = "한 번에 최대 100개까지 지울 수 있습니다.")
        List<@NotNull(message = "스토리 ID가 비어 있습니다.") Long> storyIds
) {
}
