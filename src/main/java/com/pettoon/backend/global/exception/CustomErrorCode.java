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
    STORAGE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, 1003, "이미지 저장소 처리 중 오류가 발생했습니다."),

    // Auth (2xxx)
    INVALID_KAKAO_TOKEN(UNAUTHORIZED, 2001, "유효하지 않은 카카오 Access Token입니다."),
    KAKAO_API_ERROR(BAD_GATEWAY, 2002, "카카오 API 호출 중 오류가 발생했습니다."),
    KAKAO_REQUIRED_INFO_MISSING(BAD_REQUEST, 2003, "카카오 사용자 필수 정보가 누락되었습니다."),
    INVALID_ACCESS_TOKEN(UNAUTHORIZED, 2004, "유효하지 않은 Access Token입니다."),
    ACCESS_TOKEN_EXPIRED(UNAUTHORIZED, 2005, "Access Token이 만료되었습니다."),
    INVALID_REFRESH_TOKEN(UNAUTHORIZED, 2006, "유효하지 않은 Refresh Token입니다."),
    REFRESH_TOKEN_EXPIRED(UNAUTHORIZED, 2007, "Refresh Token이 만료되었습니다."),
    TOKEN_MISSING(UNAUTHORIZED, 2008, "인증 토큰이 필요합니다."),
    REQUIRED_AGREEMENT_MISSING(BAD_REQUEST, 2009, "필수 약관에 모두 동의해야 합니다."),
    ALREADY_REGISTERED_USER(CONFLICT, 2010, "이미 가입된 사용자입니다."),

    // Pet/User (3xxx)
    ALREADY_REGISTERED_PET(HttpStatus.CONFLICT, 3001, "이미 등록된 반려동물이 있습니다."),
    PET_NOT_FOUND(HttpStatus.NOT_FOUND, 3002, "반려동물을 찾을 수 없습니다."),
    INVALID_PET_BREED(HttpStatus.BAD_REQUEST, 3003, "반려동물 종류에 맞지 않는 품종입니다.");

    private final HttpStatus httpStatus;
    private final int code;
    private final String message;
}