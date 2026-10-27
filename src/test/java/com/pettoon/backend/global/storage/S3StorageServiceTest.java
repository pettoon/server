package com.pettoon.backend.global.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/** 주소 서명은 네트워크 없이 계산되므로, 가짜 자격 증명으로 실제 서명 결과를 확인한다. */
class S3StorageServiceTest {

    private static final StorageProperties PROPERTIES =
            new StorageProperties("s3", "./build/storage", "pettoon-dev-images", "ap-southeast-2", 60);

    private S3StorageService service() {
        S3Presigner presigner = S3Presigner.builder()
                .region(Region.AP_SOUTHEAST_2)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("test-access-key", "test-secret-key")))
                .build();
        return new S3StorageService(mock(S3Client.class), presigner, PROPERTIES);
    }

    @Test
    void 업로드_주소는_버킷과_키와_유효시간을_담는다() {
        String url = service().presignPut("dev/pet-profile/12/a.jpg", "image/jpeg", 1_843_200L, Duration.ofMinutes(5));

        assertThat(url).startsWith("https://pettoon-dev-images.s3.ap-southeast-2.amazonaws.com/dev/pet-profile/12/a.jpg?");
        assertThat(queryParam(url, "X-Amz-Expires")).isEqualTo("300");
        assertThat(url).doesNotContain("test-secret-key");
    }

    @Test
    void 업로드_주소는_Content_Type과_크기를_서명해서_다른_값은_S3가_거부한다() {
        String url = service().presignPut("dev/pet-profile/12/a.jpg", "image/jpeg", 1_843_200L, Duration.ofMinutes(5));

        List<String> signedHeaders = Arrays.asList(queryParam(url, "X-Amz-SignedHeaders").split(";"));
        assertThat(signedHeaders).contains("host", "content-type", "content-length");
    }

    @Test
    void 읽기_주소는_업로드_주소와_달리_유효시간이_설정값을_따른다() {
        String url = service().presignGet("dev/pet-profile/12/a.jpg");

        assertThat(url).startsWith("https://pettoon-dev-images.s3.ap-southeast-2.amazonaws.com/dev/pet-profile/12/a.jpg?");
        assertThat(queryParam(url, "X-Amz-Expires")).isEqualTo("3600");
    }

    @Test
    void 주소_발급이_실패하면_저장소_오류로_바꾼다() {
        S3Presigner presigner = mock(S3Presigner.class);
        when(presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenThrow(new IllegalStateException("boom"));
        S3StorageService failing = new S3StorageService(mock(S3Client.class), presigner, PROPERTIES);

        assertThatThrownBy(() -> failing.presignPut("dev/a.jpg", "image/jpeg", 10, Duration.ofMinutes(5)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.STORAGE_ERROR));
    }

    @Test
    void 파일_존재_확인은_없음과_오류를_구분한다() {
        S3Client client = mock(S3Client.class);
        S3StorageService service = new S3StorageService(client, mock(S3Presigner.class), PROPERTIES);

        when(client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder().build());
        assertThat(service.exists("dev/a.jpg")).isTrue();

        when(client.headObject(any(HeadObjectRequest.class))).thenThrow(NoSuchKeyException.builder().build());
        assertThat(service.exists("dev/a.jpg")).isFalse();

        when(client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(404).message("not found").build());
        assertThat(service.exists("dev/a.jpg")).isFalse();

        when(client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(403).message("denied").build());
        assertThatThrownBy(() -> service.exists("dev/a.jpg"))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.STORAGE_ERROR));
    }

    private static String queryParam(String url, String name) {
        String query = URI.create(url).getRawQuery();
        return Arrays.stream(query.split("&"))
                .filter(pair -> pair.startsWith(name + "="))
                .map(pair -> URLDecoder.decode(pair.substring(name.length() + 1), StandardCharsets.UTF_8))
                .findFirst()
                .orElseThrow(() -> new AssertionError(name + " 이 주소에 없습니다."));
    }
}
