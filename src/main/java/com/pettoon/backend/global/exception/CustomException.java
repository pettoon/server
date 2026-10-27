package com.pettoon.backend.global.exception;

import lombok.Getter;

@Getter
public class CustomException extends RuntimeException {

    private final CustomErrorCode customErrorCode;

    /** 응답의 data에 함께 내려줄 값. 없으면 null */
    private final Object data;

    public CustomException(CustomErrorCode customErrorCode) {
        this(customErrorCode, customErrorCode.getMessage(), null);
    }

    public CustomException(CustomErrorCode customErrorCode, String message) {
        this(customErrorCode, message, null);
    }

    public CustomException(CustomErrorCode customErrorCode, Object data) {
        this(customErrorCode, customErrorCode.getMessage(), data);
    }

    private CustomException(CustomErrorCode customErrorCode, String message, Object data) {
        super(message);
        this.customErrorCode = customErrorCode;
        this.data = data;
    }
}