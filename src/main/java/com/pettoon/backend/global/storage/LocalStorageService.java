package com.pettoon.backend.global.storage;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;

/** S3 없이 개발할 때 쓰는 로컬 폴더 저장소. 임시 주소는 file: 주소로 대신한다. */
@Slf4j
public class LocalStorageService implements StorageService {

    private final Path root;

    public LocalStorageService(StorageProperties properties) {
        this.root = Path.of(properties.localDir()).toAbsolutePath().normalize();
    }

    @Override
    public void put(String key, byte[] content, String contentType) {
        try {
            Path target = resolve(key);
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException e) {
            log.error("로컬 저장 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    @Override
    public boolean exists(String key) {
        return Files.isRegularFile(resolve(key));
    }

    @Override
    public byte[] get(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            log.error("로컬 읽기 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    @Override
    public String presignGet(String key) {
        return resolve(key).toUri().toString();
    }

    /** 로컬에는 HTTP로 올릴 곳이 없으므로 저장될 파일 위치를 돌려준다. 업로드 흐름은 개발서버(S3)에서 확인한다. */
    @Override
    public String presignPut(String key, String contentType, long contentLength, Duration ttl) {
        return resolve(key).toUri().toString();
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            log.error("로컬 삭제 실패 key={}", key, e);
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
    }

    private Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }
        return target;
    }
}
