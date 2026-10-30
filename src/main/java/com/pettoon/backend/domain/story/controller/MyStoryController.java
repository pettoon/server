package com.pettoon.backend.domain.story.controller;

import com.pettoon.backend.domain.story.dto.MyStoryListResponse;
import com.pettoon.backend.domain.story.service.StoryService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Story", description = "스토리 및 댓글 관리 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users/me/stories")
public class MyStoryController {

    private final StoryService storyService;

    @Operation(
            summary = "내 스토리 목록 조회",
            description = "로그인한 사용자의 스토리를 최신순 또는 오래된순으로 커서 기반 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "내 스토리 목록 조회 성공")
    @GetMapping
    public ResponseEntity<BaseResponse<MyStoryListResponse>> getMyStories(

            @AuthenticationPrincipal Long userId,

            @Parameter(description = "정렬 기준 (latest: 최신순, oldest: 오래된순)", example = "latest")
            @RequestParam(defaultValue = "latest") String sort,

            @Parameter(description = "다음 페이지 조회 커서 (마지막 스토리 ID)", example = "12")
            @RequestParam(required = false) Long cursor,

            @Parameter(description = "조회할 스토리 수 (1~100)", example = "20")
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        storyService.getMyStories(userId, sort, cursor, size)
                )
        );
    }
}