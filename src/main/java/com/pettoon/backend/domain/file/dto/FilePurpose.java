package com.pettoon.backend.domain.file.dto;

import java.util.List;

/** 앱이 올리는 파일의 용도. directory는 S3 키의 두 번째 폴더가 된다. */
public enum FilePurpose {

    /** 반려동물 프로필 사진 */
    PET_PROFILE("pet-profile", List.of("image/jpeg", "image/png", "image/webp")),

    /** 만화를 만들 때 올리는 원본 사진. 서버가 직접 읽어 합치므로 JDK가 읽을 수 있는 형식만 받는다. */
    WEBTOON_SOURCE("webtoon-source", List.of("image/jpeg", "image/png")),

    /** 스토리에 붙이는 원본 사진 (최대 3장) */
    STORY_ORIGINAL("story-original", List.of("image/jpeg", "image/png", "image/webp"));

    private final String directory;
    private final List<String> contentTypes;

    FilePurpose(String directory, List<String> contentTypes) {
        this.directory = directory;
        this.contentTypes = contentTypes;
    }

    public String directory() {
        return directory;
    }

    /** 이 용도로 올릴 수 있는 contentType (정확히 같은 문자열만 허용) */
    public List<String> contentTypes() {
        return contentTypes;
    }
}
