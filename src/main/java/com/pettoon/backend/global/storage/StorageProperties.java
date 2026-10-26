package com.pettoon.backend.global.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pettoon.storage")
public record StorageProperties(
        String type,
        String localDir,
        String bucket,
        String region,
        int presignTtlMinutes
) {
}
