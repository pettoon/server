package com.pettoon.backend.domain.webtoon.dto;

/** 최종 UI의 수정 유형. 저장하지 않고 요청 값으로만 쓴다. */
public enum RevisionType {

    /** `원본 이미지 변경 후 수정`: 만들 때 올린 원본 사진 중 고른 사진과 완성된 결과를 함께 보내 그 컷을 다시 만든다. */
    SOURCE_IMAGE,

    /** `완성된 결과에서 수정`: 원본 사진 없이 완성된 결과만 보내 그 컷을 고친다. */
    COMPLETED_RESULT
}
