
package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "프로필 소개 수정 응답")
public record IntroductionUpdateResponse(

        @Schema(description = "사용자 ID", example = "1")
        Long userId,

        @Schema(description = "수정된 프로필 소개", example = "산책이랑 간식을 제일 좋아해요!")
        String introduction,

        @Schema(description = "수정 일시", example = "2026-11-01T15:30:00")
        LocalDateTime updatedAt

) {
}
