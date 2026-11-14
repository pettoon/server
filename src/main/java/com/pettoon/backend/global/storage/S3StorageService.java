package com.pettoon.backend.global.storage;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.time.Clock;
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
    private final PresignedUrlCache getUrlCache;

    /** 한 번에 기억하는 읽기 주소 개수. 주소 하나가 약 1KB라 최대 5MB 안팎이다. */
    private static final int MAX_CACHED_GET_URLS = 5_000;

    public S3StorageService(S3Client s3Client, S3Presigner presigner, StorageProperties properties) {
        this.s3Client = s3Client;
        this.presigner = presigner;
        this.bucket = properties.bucket();
        this.presignTtl = Duration.ofMinutes(properties.presignTtlMinutes());
        Duration reuse = Duration.ofMinutes(properties.presignReuseMinutes());
        if (reuse.isNegative() || reuse.compareTo(presignTtl) >= 0) {
            // 재사용 시간이 유효시간 이상이면 이미 만료된 주소를 내려줄 수 있어 시작할 때 막는다.
            throw new IllegalArgumentException(
                    "pettoon.storage.presign-reuse-minutes(" + properties.presignReuseMinutes()
                            + ")는 0 이상이고 presign-ttl-minutes(" + properties.presignTtlMinutes()
                            + ")보다 작아야 합니다.");
        }
        this.getUrlCache = new PresignedUrlCache(reuse, MAX_CACHED_GET_URLS, Clock.systemUTC());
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

    /**
     * 같은 key는 {@code presign-reuse-minutes} 동안 같은 주소를 돌려준다. 앱의 이미지 캐시가 주소 전체를 키로 쓰기 때문이다.
     * 권한 확인은 부르는 쪽에서 끝낸 뒤여야 한다. (주소는 키만으로 정해지고 받은 사람이 누구인지와 무관하다)
     */
    @Override
    public String presignGet(String key) {
        return getUrlCache.get(key, () -> signGet(key));
    }

    private String signGet(String key) {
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
