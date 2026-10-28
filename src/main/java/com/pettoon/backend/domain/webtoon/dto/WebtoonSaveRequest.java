package com.pettoon.backend.domain.webtoon.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param content         일기 글(최대 100자). 생략하거나 비우면 만들기 때 쓴 상황 설명(prompt)을 쓴다.
 * @param tags            WEBTOON_TAG 공통코드의 코드 목록. 최종 UI에 선택 화면이 없어 생략해도 된다.
 * @param replaceExisting 같은 날짜의 만화가 있을 때 지우고 저장할지. 기본 false(409로 알림)
 */
public record WebtoonSaveRequest(
        @Schema(description = "저장할 생성 건 ID(완성된 건)", example = "28")
        @NotNull(message = "generationId는 필수입니다.")
        Long generationId,

        @Schema(description = "일기 글(최대 100자). 생략하면 만들 때 쓴 상황 설명을 씀", example = "오늘은 한강에서 산책했어요", nullable = true)
        @Size(max = 100, message = "일기는 100자 이하여야 합니다.")
        String content,

        @Schema(description = "WEBTOON_TAG 공통코드의 코드 목록(최대 20개). 생략해도 됨", example = "[\"WALK\", \"HANGANG\"]", nullable = true)
        @Size(max = 20, message = "태그는 최대 20개입니다.")
        List<@NotBlank(message = "태그가 비어 있습니다.") String> tags,

        @Schema(description = "같은 날짜의 만화가 있을 때 지우고 저장할지. 기본 false이고, false면 409로 알림", example = "false", nullable = true)
        Boolean replaceExisting
) {
}
