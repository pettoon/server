package com.pettoon.backend.domain.common.dto;

import java.util.List;

public record CommonCodeGroupResponse(
        String groupCode,
        String groupName,
        List<CommonCodeItemResponse> codes
) {
}
