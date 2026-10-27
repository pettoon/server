package com.pettoon.backend.global.storage;

import java.time.Duration;

public interface StorageService {

    /** key 위치에 파일을 저장한다. 같은 key가 있으면 덮어쓴다. */
    void put(String key, byte[] content, String contentType);

    /** key의 파일이 있는지 확인한다. */
    boolean exists(String key);

    /** key의 파일 내용을 읽는다. */
    byte[] get(String key);

    /** 앱에 내려줄 읽기용 임시 주소를 만든다. */
    String presignGet(String key);

    /**
     * 앱이 파일을 직접 올릴 PUT 주소를 만든다.
     * 앱은 같은 contentType으로, contentLength와 같은 크기의 본문을 보내야 한다. 다르면 S3가 거부한다.
     */
    String presignPut(String key, String contentType, long contentLength, Duration ttl);

    void delete(String key);
}
