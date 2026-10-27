package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonContentUpdateRequest;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.service.WebtoonService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@Tag(name = "Webtoon", description = "홈·캘린더·만화 상세 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/webtoons")
public class WebtoonController {

    private final WebtoonService webtoonService;

    @Operation(
            summary = "날짜별 만화 조회",
            description = "선택한 날짜의 내 만화를 조회합니다. 그 날짜에 만화가 없으면 webtoon이 null입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/by-date")
    public ResponseEntity<BaseResponse<WebtoonByDateResponse>> getByDate(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "조회할 날짜 (yyyy-MM-dd)", example = "2026-10-28", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.getByDate(userId, date)));
    }

    @Operation(
            summary = "캘린더 조회",
            description = "from~to(양끝 포함, 최대 62일) 사이에 만화가 있는 날을 날짜순으로 돌려줍니다. "
                    + "monthCount는 from이 속한 달의 만화 수, totalCount는 전체 만화 수입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/calendar")
    public ResponseEntity<BaseResponse<WebtoonCalendarResponse>> getCalendar(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "시작 날짜 (yyyy-MM-dd)", example = "2026-10-01", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,

            @Parameter(description = "끝 날짜 (yyyy-MM-dd)", example = "2026-10-31", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.getCalendar(userId, from, to)));
    }

    @Operation(
            summary = "만화 상세 조회",
            description = "내 만화의 컷, 일기 문구, 해시태그, 원본 사진, 담긴 앨범, 연결된 스토리 수를 조회합니다. "
                    + "남의 만화나 없는 만화는 404입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "404", description = "만화를 찾을 수 없음")
    @GetMapping("/{webtoonId}")
    public ResponseEntity<BaseResponse<WebtoonDetailResponse>> getDetail(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long webtoonId
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.getDetail(userId, webtoonId)));
    }

    @Operation(
            summary = "일기 문구 수정",
            description = "내 만화의 일기 문구(최대 100자)를 수정합니다. 기록 날짜는 바뀌지 않습니다."
    )
    @ApiResponse(responseCode = "200", description = "수정 성공")
    @ApiResponse(responseCode = "404", description = "만화를 찾을 수 없음")
    @PatchMapping("/{webtoonId}")
    public ResponseEntity<BaseResponse<WebtoonDetailResponse>> updateContent(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long webtoonId,
            @Valid @RequestBody WebtoonContentUpdateRequest request
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(webtoonService.updateContent(userId, webtoonId, request.content()))
        );
    }
}
