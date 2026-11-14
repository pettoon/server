package com.pettoon.backend.global.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param presignTtlMinutes   읽기용 임시 주소의 유효시간(분)
 * @param presignReuseMinutes 같은 파일의 읽기용 임시 주소를 다시 쓰는 시간(분). 0이면 재사용하지 않는다.
 *                            유효시간보다 짧아야 하며, 앱이 받는 주소는 항상 (유효시간 - 재사용 시간) 이상 남는다.
 */
@ConfigurationProperties(prefix = "pettoon.storage")
public record StorageProperties(
        String type,
        String localDir,
        String bucket,
        String region,
        int presignTtlMinutes,
        @DefaultValue("30") int presignReuseMinutes
) {
}
