package com.pettoon.backend.global.storage;

public interface StorageService {

    /** key 위치에 파일을 저장한다. 같은 key가 있으면 덮어쓴다. */
    void put(String key, byte[] content, String contentType);

    /** key의 파일 내용을 읽는다. */
    byte[] get(String key);

    /** 앱에 내려줄 읽기용 임시 주소를 만든다. */
    String presignGet(String key);

    void delete(String key);
}
