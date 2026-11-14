package com.pettoon.backend.support;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 테스트용 저장소. 메모리에만 저장하고, 읽기 주소는 "url:키" 모양의 문자열로 대신한다. */
public class InMemoryStorageService implements StorageService {

    private final Map<String, byte[]> files = new ConcurrentHashMap<>();

    @Override
    public void put(String key, byte[] content, String contentType) {
        files.put(key, content);
    }

    @Override
    public boolean exists(String key) {
        return files.containsKey(key);
    }

    @Override
    public byte[] get(String key) {
        byte[] content = files.get(key);
        if (content == null) {
            throw new CustomException(CustomErrorCode.STORAGE_ERROR);
        }
        return content;
    }

    @Override
    public String presignGet(String key) {
        return "url:" + key;
    }

    @Override
    public String presignPut(String key, String contentType, long contentLength, Duration ttl) {
        return "put:" + key;
    }

    @Override
    public void delete(String key) {
        files.remove(key);
    }

    public Set<String> keys() {
        return Set.copyOf(files.keySet());
    }
}
