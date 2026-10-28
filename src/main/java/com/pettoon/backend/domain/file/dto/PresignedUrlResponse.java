package com.pettoon.backend.domain.file.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param uploadUrl 이 주소로 파일을 PUT한다. 주소 자체가 권한이므로 로그에 남기지 않는다.
 * @param fileKey   업로드가 끝나면 도메인 API(만화 생성 등)에 이 값을 보낸다.
 * @param expiresIn uploadUrl이 유효한 시간(초)
 */
public record PresignedUrlResponse(
        @Schema(description = "이 주소로 파일을 PUT함. 주소 자체가 권한이라 로그에 남기지 않음", example = "https://example.com/dev/webtoon-source/2/a1b2.png?signature=...")
        String uploadUrl,

        @Schema(description = "업로드 뒤 도메인 API(만화 생성 등)에 보낼 값", example = "dev/webtoon-source/2/a1b2.png")
        String fileKey,

        @Schema(description = "uploadUrl이 유효한 시간(초)", example = "300")
        long expiresIn
) {
}
