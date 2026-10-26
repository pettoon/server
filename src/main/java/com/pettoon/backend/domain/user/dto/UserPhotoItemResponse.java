package com.pettoon.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "내 원본 사진 목록 항목")
public record UserPhotoItemResponse(

        @Schema(description = "원본 사진 ID", example = "25")
        Long photoId,

        @Schema(
                description = "원본 사진 URL",
                example = "https://example.com/photo.jpg"
        )
        String imageUrl,

        @Schema(
                description = "원본 사진 업로드 일시",
                example = "2026-10-24T15:00:00"
        )
        String createdAt
) {
}