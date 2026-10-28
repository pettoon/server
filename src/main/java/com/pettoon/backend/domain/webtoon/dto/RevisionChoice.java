package com.pettoon.backend.domain.webtoon.dto;

/** `사용할 이미지를 선택해주세요` 화면의 선택 */
public enum RevisionChoice {

    /** 수정 전: 원래 결과를 그대로 쓰고 수정본은 버린다. */
    BEFORE,

    /** 수정 후: 수정본으로 바꾼다. */
    AFTER
}
