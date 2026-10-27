package com.pettoon.backend.global.storage;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@Slf4j
public class S3StorageService implements StorageService {

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final String bucket;
    private final Duration presignTtl;

    public S3StorageService(S3Client s3Client, S3Presigner presigner, StorageProperties properties) {
        this.s3Client = s3Client;
        this.presigner = presigner;
        this.bucket = properties.bucket();
        this.presignTtl = Duration.ofMinutes(properties.presignTtlMinutes());
    }

    @Override
    public void put(String key, byte[] content, String contentType) {
        try {
            s3Client.putObject(
                    PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
                    RequestBody.fromBytes(content));
        } catch (RuntimeException e) {
            log.error("S3 업로드 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    @Override
    public boolean exists(String key) {
        try {
            s3Client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            log.error("S3 파일 확인 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        } catch (RuntimeException e) {
            log.error("S3 파일 확인 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    @Override
    public byte[] get(String key) {
        try {
            return s3Client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build())
                    .asByteArray();
        } catch (RuntimeException e) {
            log.error("S3 다운로드 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    @Override
    public String presignGet(String key) {
        try {
            GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                    .signatureDuration(presignTtl)
                    .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                    .build();
            return presigner.presignGetObject(request).url().toString();
        } catch (RuntimeException e) {
            log.error("S3 임시 주소 발급 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    @Override
    public String presignPut(String key, String contentType, long contentLength, Duration ttl) {
        try {
            PutObjectPresignRequest request = PutObjectPresignRequest.builder()
                    .signatureDuration(ttl)
                    .putObjectRequest(PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(contentType)
                            .contentLength(contentLength)
                            .build())
                    .build();
            return presigner.presignPutObject(request).url().toString();
        } catch (RuntimeException e) {
            // 주소 자체가 권한이므로 로그에는 key만 남긴다.
            log.error("S3 업로드 주소 발급 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    @Override
    public void delete(String key) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (RuntimeException e) {
            log.error("S3 삭제 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }
}
