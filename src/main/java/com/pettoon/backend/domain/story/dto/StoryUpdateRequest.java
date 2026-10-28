package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "스토리 수정 요청. 보내지 않은(null) 항목은 바꾸지 않는다.")
public record StoryUpdateRequest(

        @Schema(description = "바꿀 내 웹툰 ID", example = "15")
        Long webtoonId,

        @Schema(description = "원본 사진 키 목록(최대 3)으로 통째로 바꾼다. 빈 목록이면 모두 지운다. 빠진 사진 파일은 지워진다.",
                example = "[\"dev/story-original/1/3f2a0c9e-0000-4000-8000-000000000001.jpg\"]")
        @Size(max = 3, message = "원본 사진은 최대 3장입니다.")
        List<@NotBlank(message = "원본 사진 키가 비어 있습니다.") String> originalImageKeys,

        @Schema(description = "바꿀 스토리 내용(최대 100자). 빈 문자열이면 내용을 지운다.",
                example = "오늘은 새로운 웹툰으로 수정했어요!")
        @Size(max = 100, message = "내용은 100자 이하여야 합니다.")
        String content,

        @Schema(description = "바꿀 공개 범위 (PUBLIC, FRIENDS)", example = "FRIENDS")
        String visibility
) {
}
