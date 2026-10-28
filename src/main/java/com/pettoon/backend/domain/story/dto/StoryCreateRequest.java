package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "스토리 등록 요청")
public record StoryCreateRequest(

        @Schema(description = "연결할 내 웹툰 ID. 같은 웹툰으로 스토리를 여러 번 올릴 수 있다.",
                example = "12",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "webtoonId는 필수입니다.")
        Long webtoonId,

        @Schema(description = "원본 사진 키 목록(최대 3). 업로드 주소 발급(POST /files/presigned-url, purpose=STORY_ORIGINAL)로 올린 fileKey. 생략하거나 비워도 된다.",
                example = "[\"dev/story-original/1/3f2a0c9e-0000-4000-8000-000000000001.jpg\"]")
        @Size(max = 3, message = "원본 사진은 최대 3장입니다.")
        List<@NotBlank(message = "원본 사진 키가 비어 있습니다.") String> originalImageKeys,

        @Schema(description = "스토리 내용(최대 100자)",
                example = "오늘 초코랑 공원에서 신나게 놀았어요!")
        @Size(max = 100, message = "내용은 100자 이하여야 합니다.")
        String content,

        @Schema(description = "공개 범위 (PUBLIC, FRIENDS). 생략하면 PUBLIC",
                example = "PUBLIC")
        String visibility
) {
}
