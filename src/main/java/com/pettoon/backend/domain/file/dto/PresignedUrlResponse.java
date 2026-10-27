package com.pettoon.backend.domain.file.dto;

/**
 * @param uploadUrl 이 주소로 파일을 PUT한다. 주소 자체가 권한이므로 로그에 남기지 않는다.
 * @param fileKey   업로드가 끝나면 도메인 API(만화 생성 등)에 이 값을 보낸다.
 * @param expiresIn uploadUrl이 유효한 시간(초)
 */
public record PresignedUrlResponse(
        String uploadUrl,
        String fileKey,
        long expiresIn
) {
}
