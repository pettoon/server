package com.pettoon.backend.domain.webtoon.dto;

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
        @NotNull(message = "generationId는 필수입니다.")
        Long generationId,

        @Size(max = 100, message = "일기는 100자 이하여야 합니다.")
        String content,

        @Size(max = 20, message = "태그는 최대 20개입니다.")
        List<@NotBlank(message = "태그가 비어 있습니다.") String> tags,

        Boolean replaceExisting
) {
}
