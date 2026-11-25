package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * @param imageUrl         3컷 합성 이미지
 * @param cuts             컷 1~3 이미지
 * @param tags             해시태그 코드(WEBTOON_TAG)
 * @param tagNames         화면에 보여 줄 해시태그 이름. tags와 같은 순서
 * @param sourceImageUrls  만화를 만들 때 올린 원본 사진
 * @param albumIds         이 만화를 담은 앨범
 * @param linkedStoryCount 이 만화로 올린 스토리 수 (삭제 알럿용)
 * @param generationId     이 만화를 만든 생성 건 ID (컷 수정 시작용)
 * @param revisionUsed     컷 수정을 이미 썼는지 (생성 건당 1회)
 */
public record WebtoonDetailResponse(
        @Schema(description = "만화 ID", example = "16")
        Long id,

        @Schema(description = "3컷 합성 이미지 임시 주소", example = "https://example.com/merged.png")
        String imageUrl,

        @Schema(description = "컷 1~3 이미지 임시 주소", example = "[\"https://example.com/cut-1.png\", \"https://example.com/cut-2.png\", \"https://example.com/cut-3.png\"]")
        List<String> cuts,

        @Schema(description = "일기 글", example = "오늘은 한강에서 산책했어요")
        String content,

        @Schema(description = "해시태그 코드", example = "[\"WALK\", \"HANGANG\"]")
        List<String> tags,

        @Schema(description = "화면에 보여 줄 해시태그 이름. tags와 같은 순서", example = "[\"산책\", \"한강\"]")
        List<String> tagNames,

        @Schema(description = "기록 날짜", example = "2026-10-29")
        LocalDate recordDate,

        @Schema(description = "만화를 만들 때 올린 원본 사진 임시 주소", example = "[\"https://example.com/src-1.png\", \"https://example.com/src-2.png\", \"https://example.com/src-3.png\"]")
        List<String> sourceImageUrls,

        @Schema(description = "즐겨찾기 여부", example = "false")
        boolean isFavorite,

        @Schema(description = "이 만화를 담은 앨범 ID", example = "[3, 7]")
        List<Long> albumIds,

        @Schema(description = "이 만화로 올린 스토리 수(삭제 알럿용)", example = "2")
        long linkedStoryCount,

        @Schema(description = "이 만화를 만든 생성 건 ID. 컷 수정(POST /webtoon-generations/{generationId}/revisions)에 쓴다", example = "42")
        Long generationId,

        @Schema(description = "이 생성 건에서 컷 수정을 이미 썼는지(생성 건당 1회). true면 수정하기 버튼을 막는다", example = "false")
        boolean revisionUsed
) {
}
