package com.pettoon.backend.domain.common.dto;

import com.pettoon.backend.domain.common.entity.CommonCode;

public record CommonCodeItemResponse(
        String code,
        String name,
        String description,
        int sortOrder
) {

    public static CommonCodeItemResponse from(CommonCode commonCode) {
        return new CommonCodeItemResponse(
                commonCode.getCode(),
                commonCode.getCodeName(),
                commonCode.getDescription(),
                commonCode.getSortOrder()
        );
    }
}
