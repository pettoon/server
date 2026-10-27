package com.pettoon.backend.domain.common.controller;

import com.pettoon.backend.domain.common.dto.CommonCodeListResponse;
import com.pettoon.backend.domain.common.service.CommonCodeService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Common", description = "공통코드(선택 목록) API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/common-codes")
public class CommonCodeController {

    private final CommonCodeService commonCodeService;

    @Operation(
            summary = "공통코드 조회",
            description = "사용 중인 공통코드를 그룹별로, 정렬 순서대로 조회합니다. "
                    + "groups를 생략하면 사용 중인 모든 그룹을 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "공통코드 조회 성공")
    @GetMapping
    public ResponseEntity<BaseResponse<CommonCodeListResponse>> getCommonCodes(
            @Parameter(
                    description = "조회할 그룹 코드를 쉼표로 구분 (생략하면 전체)",
                    example = "PET_SPECIES,PET_GENDER"
            )
            @RequestParam(required = false) List<String> groups
    ) {
        CommonCodeListResponse response = commonCodeService.getCodes(groups);

        return ResponseEntity.ok(BaseResponse.success(response));
    }
}
