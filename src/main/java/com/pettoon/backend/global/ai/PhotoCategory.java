package com.pettoon.backend.global.ai;

/** 동물 판별 결과. 판별 모델이 컷마다 돌려주는 값과 같다. */
public enum PhotoCategory {

    /** 실제 동물이 찍힌 사진 (동물과 사람이 같이 있어도 해당) */
    ANIMAL_PHOTO("animal_photo"),

    /** 인형, 피규어, 만화, 그림 */
    TOY_OR_DRAWING("toy_or_drawing"),

    /** 동물이 없는 사진 */
    NONE("none");

    private final String apiValue;

    PhotoCategory(String apiValue) {
        this.apiValue = apiValue;
    }

    public String apiValue() {
        return apiValue;
    }

    /** 모르는 값은 통과시키지 않도록 NONE으로 본다. */
    public static PhotoCategory fromApi(String value) {
        for (PhotoCategory category : values()) {
            if (category.apiValue.equals(value)) {
                return category;
            }
        }
        return NONE;
    }
}
