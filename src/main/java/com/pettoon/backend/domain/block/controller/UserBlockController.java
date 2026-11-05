
package com.pettoon.backend.domain.block.controller;

import com.pettoon.backend.domain.block.dto.BlockedUserResponse;
import com.pettoon.backend.domain.block.service.UserBlockService;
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

import java.util.List;

@Tag(name = "Block", description = "사용자 차단 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class UserBlockController {

    private final UserBlockService userBlockService;

    @Operation(
            summary = "사용자 차단",
            description = "로그인한 사용자가 특정 사용자를 차단합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "사용자 차단 성공"
    )
    @PostMapping("/{userId}/blocks")
    public ResponseEntity<BaseResponse<Void>> blockUser(
            @AuthenticationPrincipal Long loginUserId,

            @Parameter(
                    description = "차단할 사용자 ID",
                    example = "4",
                    required = true
            )
            @PathVariable Long userId
    ) {
        userBlockService.blockUser(loginUserId, userId);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }

    @Operation(
            summary = "사용자 차단 해제",
            description = "로그인한 사용자가 직접 차단한 사용자의 차단을 해제합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "사용자 차단 해제 성공"
    )
    @DeleteMapping("/{userId}/blocks")
    public ResponseEntity<BaseResponse<Void>> unblockUser(
            @AuthenticationPrincipal Long loginUserId,

            @Parameter(
                    description = "차단을 해제할 사용자 ID",
                    example = "4",
                    required = true
            )
            @PathVariable Long userId
    ) {
        userBlockService.unblockUser(loginUserId, userId);

        return ResponseEntity.ok(
                BaseResponse.success(null)
        );
    }

    @Operation(
            summary = "차단 사용자 목록 조회",
            description = "로그인한 사용자가 차단한 사용자 목록을 조회합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "차단 사용자 목록 조회 성공"
    )
    @GetMapping("/me/blocks")
    public ResponseEntity<BaseResponse<List<BlockedUserResponse>>> getBlockedUsers(
            @AuthenticationPrincipal Long loginUserId
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(
                        userBlockService.getBlockedUsers(loginUserId)
                )
        );
    }
}
