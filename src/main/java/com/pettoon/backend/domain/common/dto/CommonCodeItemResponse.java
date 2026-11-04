package com.pettoon.backend.domain.common.dto;

import com.pettoon.backend.domain.common.entity.CommonCode;
import io.swagger.v3.oas.annotations.media.Schema;

public record CommonCodeItemResponse(
        String code,
        String name,
        String description,
        int sortOrder,
        @Schema(description = "코드별 부가 값. 그룹마다 뜻이 다르다. 그림체(WEBTOON_STYLE)는 이미지 생성 그림체 문구이고, "
                + "값이 없는 코드는 null", nullable = true)
        String optionValue
) {

    public static CommonCodeItemResponse from(CommonCode commonCode) {
        return new CommonCodeItemResponse(
                commonCode.getCode(),
                commonCode.getCodeName(),
                commonCode.getDescription(),
                commonCode.getSortOrder(),
                commonCode.getOptionValue()
        );
    }
}
