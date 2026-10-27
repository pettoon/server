package com.pettoon.backend.domain.file.dto;

/** 앱이 올리는 파일의 용도. directory는 S3 키의 두 번째 폴더가 된다. */
public enum FilePurpose {

    /** 반려동물 프로필 사진 */
    PET_PROFILE("pet-profile"),

    /** 만화를 만들 때 올리는 원본 사진 */
    WEBTOON_SOURCE("webtoon-source"),

    /** 스토리에 붙이는 원본 사진 (최대 3장) */
    STORY_ORIGINAL("story-original");

    private final String directory;

    FilePurpose(String directory) {
        this.directory = directory;
    }

    public String directory() {
        return directory;
    }
}
