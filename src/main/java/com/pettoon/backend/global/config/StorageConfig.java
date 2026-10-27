package com.pettoon.backend.global.config;

import com.pettoon.backend.global.storage.LocalStorageService;
import com.pettoon.backend.global.storage.S3StorageService;
import com.pettoon.backend.global.storage.StorageProperties;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.UploadProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@EnableConfigurationProperties({StorageProperties.class, UploadProperties.class})
public class StorageConfig {

    @Bean
    public StorageService storageService(StorageProperties properties) {
        if ("s3".equalsIgnoreCase(properties.type())) {
            // 자격 증명은 기본 체인(EC2 IAM 역할, 환경변수 등)에서 자동으로 찾는다.
            Region region = Region.of(properties.region());
            S3Client client = S3Client.builder().region(region).build();
            S3Presigner presigner = S3Presigner.builder().region(region).build();
            return new S3StorageService(client, presigner, properties);
        }
        return new LocalStorageService(properties);
    }
}
