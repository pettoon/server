package com.pettoon.backend.domain.file.controller;

import com.pettoon.backend.domain.file.dto.PresignedUrlRequest;
import com.pettoon.backend.domain.file.dto.PresignedUrlResponse;
import com.pettoon.backend.domain.file.service.FileService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "File", description = "파일 업로드 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    @Operation(
            summary = "업로드 주소 발급",
            description = "앱이 S3에 사진을 직접 올릴 수 있는 임시 PUT 주소와 fileKey를 발급합니다. "
                    + "uploadUrl로 사진을 PUT할 때 Content-Type은 요청한 contentType과, 본문 크기는 fileSize와 같아야 합니다. "
                    + "업로드가 끝나면 fileKey를 만화 생성 등 도메인 API에 보냅니다."
    )
    @ApiResponse(responseCode = "200", description = "발급 성공")
    @ApiResponse(responseCode = "400", description = "허용되지 않는 형식이거나 크기 초과, 잘못된 입력")
    @PostMapping("/presigned-url")
    public ResponseEntity<BaseResponse<PresignedUrlResponse>> createUploadUrl(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody PresignedUrlRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(
                fileService.createUploadUrl(userId, request.purpose(), request.contentType(), request.fileSize())));
    }
}
