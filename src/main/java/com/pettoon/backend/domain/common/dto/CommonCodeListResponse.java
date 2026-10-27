package com.pettoon.backend.domain.common.dto;

import java.util.List;

public record CommonCodeListResponse(
        List<CommonCodeGroupResponse> groups
) {
}
