package com.pettoon.backend.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

@Getter
@RequiredArgsConstructor
public enum CustomErrorCode {

    // Common (1xxx)
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, 1001, "서버 내부에 오류가 있습니다."),
    INVALID_INPUT(BAD_REQUEST, 1002, "잘못된 입력값입니다."),

    // Auth (2xxx)
    INVALID_KAKAO_TOKEN(UNAUTHORIZED, 2001, "유효하지 않은 카카오 Access Token입니다."),
    KAKAO_API_ERROR(BAD_GATEWAY, 2002, "카카오 API 호출 중 오류가 발생했습니다."),
    KAKAO_REQUIRED_INFO_MISSING(BAD_REQUEST, 2003, "카카오 사용자 필수 정보가 누락되었습니다.");

    private final HttpStatus httpStatus;
    private final int code;
    private final String message;
}