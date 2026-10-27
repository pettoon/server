package com.pettoon.backend.domain.file.service;

import com.pettoon.backend.domain.file.dto.FilePurpose;
import com.pettoon.backend.domain.file.dto.PresignedUrlResponse;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.UploadProperties;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 앱이 S3에 직접 올릴 파일의 업로드 주소를 만들고, 앱이 보낸 fileKey가 내 파일인지 확인한다.
 *
 * <p>fileKey 규칙: {keyPrefix}/{용도 폴더}/{userId}/{UUID}.{확장자}
 */
@Service
@RequiredArgsConstructor
public class FileService {

    /** 허용하는 contentType과 파일 확장자. 값은 요청 그대로 서명에 쓰므로 정규화하지 않는다. */
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    private static final Pattern FILE_NAME = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)");

    private final StorageService storageService;
    private final UploadProperties uploadProperties;

    public PresignedUrlResponse createUploadUrl(Long userId, FilePurpose purpose, String contentType, long fileSize) {
        String extension = EXTENSIONS.get(contentType);
        if (extension == null || !purpose.contentTypes().contains(contentType)) {
            throw new CustomException(CustomErrorCode.FILE_TYPE_NOT_ALLOWED,
                    String.join(", ", purpose.contentTypes()) + " 형식만 올릴 수 있습니다.");
        }
        long maxBytes = uploadProperties.maxFileSizeBytes();
        if (fileSize > maxBytes) {
            throw new CustomException(CustomErrorCode.FILE_TOO_LARGE,
                    "파일 크기는 " + maxBytes / (1024 * 1024) + "MB 이하여야 합니다.");
        }

        String fileKey = keyPrefixOf(userId, purpose) + UUID.randomUUID() + "." + extension;
        Duration ttl = Duration.ofMinutes(uploadProperties.urlTtlMinutes());
        String uploadUrl = storageService.presignPut(fileKey, contentType, fileSize, ttl);

        return new PresignedUrlResponse(uploadUrl, fileKey, ttl.toSeconds());
    }

    /**
     * 앱이 보낸 fileKey가 내가 이 용도로 받은 경로인지 확인한다. 아니면 400.
     * 남의 파일이나 다른 용도의 파일, 임의의 경로를 도메인 데이터에 연결하지 못하게 막는다.
     */
    public void requireOwnedKey(Long userId, FilePurpose purpose, String fileKey) {
        String folder = keyPrefixOf(userId, purpose);
        if (fileKey == null
                || !fileKey.startsWith(folder)
                || !FILE_NAME.matcher(fileKey.substring(folder.length())).matches()) {
            throw new CustomException(CustomErrorCode.INVALID_FILE_KEY);
        }
    }

    private String keyPrefixOf(Long userId, FilePurpose purpose) {
        return uploadProperties.keyPrefix() + "/" + purpose.directory() + "/" + userId + "/";
    }
}
