package com.pettoon.backend.global.storage;

/**
 * 축소본(썸네일) 파일의 키 규칙. 원본과 같은 폴더에 {@code <원본 이름>-thumb.jpg}로 저장한다.
 *
 * <p>키가 원본 키에서 정해지므로, 원본을 지울 때 축소본 키를 따로 기억하지 않아도 함께 지울 수 있다.
 * (DB의 축소본 키 컬럼은 "축소본이 실제로 만들어졌는지"를 알려 주는 용도다)
 */
public final class ThumbnailKeys {

    static final String SUFFIX = "-thumb.jpg";

    private ThumbnailKeys() {
    }

    /** 원본 키의 축소본 키. 키가 비었거나 이미 축소본이면 null. */
    public static String of(String originalKey) {
        if (originalKey == null || originalKey.isBlank() || originalKey.endsWith(SUFFIX)) {
            return null;
        }
        int slash = originalKey.lastIndexOf('/');
        int dot = originalKey.lastIndexOf('.');
        String base = dot > slash ? originalKey.substring(0, dot) : originalKey;
        return base + SUFFIX;
    }

    /** 화면에 보여줄 키. 축소본이 있으면 축소본, 없으면 원본. */
    public static String display(String originalKey, String thumbnailKey) {
        return thumbnailKey == null || thumbnailKey.isBlank() ? originalKey : thumbnailKey;
    }
}
