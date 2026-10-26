package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내 스토리 목록 조회 응답")
public record UserStoryListResponse(

        @Schema(description = "내가 작성한 스토리 목록")
        List<UserStoryItemResponse> stories
) {
}