package com.pettoon.backend.global.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 앱이 직접 올리는 파일의 규칙. (docs/S3_이미지_업로드_가이드.md)
 *
 * @param keyPrefix        S3 키의 맨 앞 폴더. 서버 IAM 정책의 허용 경로(dev/*)와 같아야 한다.
 * @param maxFileSizeBytes 파일 하나의 최대 크기. 아직 팀에서 정하지 않은 임시값(10MB)이다.
 * @param urlTtlMinutes    업로드 주소가 유효한 시간(분)
 */
@ConfigurationProperties(prefix = "pettoon.upload")
public record UploadProperties(
        @DefaultValue("dev") String keyPrefix,
        @DefaultValue("10485760") long maxFileSizeBytes,
        @DefaultValue("5") int urlTtlMinutes
) {
}
