
package com.pettoon.backend.domain.story.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "스토리 목록 항목")
public record StoryListItemResponse(

        @Schema(description = "스토리 ID", example = "12")
        Long storyId,

        @Schema(description = "스토리 작성자 ID", example = "1")
        Long userId,

        @Schema(description = "반려동물 ID", example = "3")
        Long petId,

        @Schema(description = "반려동물 이름", example = "초코")
        String petName,

        @Schema(description = "반려동물 프로필 이미지 URL. 작은 이미지용 축소본(긴 변 256px JPEG)이고, 축소본이 없으면 원본",
                example = "https://example.com/pet.jpg")
        String profileImageUrl,

        @Schema(description = "스토리 웹툰 이미지 URL. 전체·친구 스토리 목록에서는 목록용 축소본(가로 720px JPEG, 없으면 원본), "
                + "스토리 상세에서는 원본",
                example = "https://example.com/webtoon.jpg")
        String imageUrl,

        @Schema(description = "원본 사진 비공개 여부 (true: 비공개, false: 공개)",
                example = "false")
        Boolean sourceImagesPrivate,

        @Schema(description = "공개 가능한 원본 사진 URL 목록 (비공개 시 빈 배열)")
        List<String> sourceImageUrls,

        @Schema(description = "스토리 내용", example = "오늘은 공원에서 신나게 놀았어요!")
        String content,

        @Schema(description = "좋아요 수", example = "24")
        Integer likeCount,

        @Schema(description = "댓글 수", example = "5")
        Integer commentCount,

        @Schema(description = "현재 사용자의 좋아요 여부", example = "true")
        Boolean isLiked,

        @Schema(description = "스토리 작성 일시",
                example = "2026-10-23T15:30:00")
        String createdAt
) {
}
