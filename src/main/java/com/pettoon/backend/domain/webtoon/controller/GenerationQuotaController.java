package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.GenerationQuotaResponse;
import com.pettoon.backend.domain.webtoon.service.GenerationQuotaService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Webtoon", description = "만화 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users/me/generation-quota")
public class GenerationQuotaController {

    private final GenerationQuotaService generationQuotaService;

    @Operation(
            summary = "남은 만화 생성 횟수 조회",
            description = "오늘(하루 한도)과 이번 달(월 한도)에 이미지 생성 API를 호출한 횟수와 남은 횟수, 초기화 시각을 조회합니다. "
                    + "컷 수정(재생성)도 횟수에 포함됩니다. 기준은 한국 시간입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping
    public ResponseEntity<BaseResponse<GenerationQuotaResponse>> getQuota(
            @AuthenticationPrincipal Long userId
    ) {
        return ResponseEntity.ok(BaseResponse.success(generationQuotaService.getQuota(userId)));
    }
}
