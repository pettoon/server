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
    FILE_TYPE_NOT_ALLOWED(BAD_REQUEST, 1004, "허용되지 않는 파일 형식입니다."),
    FILE_TOO_LARGE(BAD_REQUEST, 1005, "파일 크기가 너무 큽니다."),
    INVALID_FILE_KEY(BAD_REQUEST, 1006, "올바르지 않은 파일 경로입니다."),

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
    INVALID_REVIEW_LOGIN(UNAUTHORIZED, 2011, "아이디 또는 비밀번호가 올바르지 않습니다."),

    // Pet/User (3xxx)
    ALREADY_REGISTERED_PET(HttpStatus.CONFLICT, 3001, "이미 등록된 반려동물이 있습니다."),
    PET_NOT_FOUND(HttpStatus.NOT_FOUND, 3002, "반려동물을 찾을 수 없습니다."),
    INVALID_PET_BREED(HttpStatus.BAD_REQUEST, 3003, "반려동물 종류에 맞지 않는 품종입니다."),
    USER_NOT_FOUND(NOT_FOUND, 3004, "사용자를 찾을 수 없습니다."),
    CANNOT_FOLLOW_SELF(BAD_REQUEST, 3005, "자기 자신을 팔로우할 수 없습니다."),
    ALREADY_FOLLOWING(CONFLICT, 3006, "이미 팔로우한 사용자입니다."),
    FOLLOW_NOT_FOUND(NOT_FOUND, 3007, "팔로우 관계를 찾을 수 없습니다."),

    // Webtoon (4xxx)
    WEBTOON_NOT_FOUND(NOT_FOUND, 4001, "만화를 찾을 수 없습니다."),
    NOT_ANIMAL_PHOTO(UNPROCESSABLE_ENTITY, 4002, "동물 사진이 아닌 사진이 있어요."),
    DAILY_LIMIT_EXCEEDED(TOO_MANY_REQUESTS, 4003, "오늘 만들 수 있는 횟수를 모두 썼어요."),
    MONTHLY_LIMIT_EXCEEDED(TOO_MANY_REQUESTS, 4004, "이번 달 만들 수 있는 횟수를 모두 썼어요."),
    RATE_LIMITED(TOO_MANY_REQUESTS, 4005, "요청이 너무 많아요. 잠시 후 다시 시도해주세요."),
    SERVICE_BUDGET_EXCEEDED(SERVICE_UNAVAILABLE, 4006, "이번 달 만화 생성 가능량을 모두 사용했어요."),
    PET_REQUIRED(NOT_FOUND, 4007, "반려동물을 먼저 등록해주세요."),
    INVALID_IMAGE(BAD_REQUEST, 4008, "읽을 수 없는 사진이에요. 다른 사진으로 시도해주세요."),
    GENERATION_BUSY(SERVICE_UNAVAILABLE, 4009, "지금 만화를 만드는 요청이 많아요. 잠시 후 다시 시도해주세요."),
    AI_SERVICE_ERROR(BAD_GATEWAY, 4010, "사진을 확인하지 못했어요. 잠시 후 다시 시도해주세요."),
    GENERATION_NOT_FOUND(NOT_FOUND, 4011, "만화 생성 내역을 찾을 수 없습니다."),
    GENERATION_NOT_CANCELABLE(CONFLICT, 4012, "이미 끝난 생성은 중단할 수 없어요."),
    GENERATION_NOT_READY(CONFLICT, 4013, "아직 완성되지 않은 만화예요."),
    WEBTOON_ALREADY_SAVED(CONFLICT, 4014, "이미 저장한 만화예요."),
    WEBTOON_ALREADY_EXISTS(CONFLICT, 4015, "같은 날짜에 이미 만화가 있어요."),
    INVALID_TAG(BAD_REQUEST, 4016, "사용할 수 없는 태그가 있어요."),
    REVISION_ALREADY_USED(CONFLICT, 4017, "이 만화는 이미 한 번 수정했어요. 수정은 한 번만 가능해요."),
    REVISION_NOT_ALLOWED(CONFLICT, 4018, "수정한 결과는 다시 수정할 수 없어요."),
    REVISION_ALREADY_SELECTED(CONFLICT, 4019, "이미 선택을 마친 수정이에요."),
    INAPPROPRIATE_PROMPT(UNPROCESSABLE_ENTITY, 4020, "상황 설명에 사용할 수 없는 표현이 있어요. 내용을 바꿔 다시 시도해주세요."),

    // Album (5xxx)
    ALBUM_NOT_FOUND(NOT_FOUND, 5001, "앨범을 찾을 수 없습니다."),
    WEBTOON_NOT_IN_ALBUM(BAD_REQUEST, 5002, "앨범에 담긴 만화만 표지로 지정할 수 있어요."),

    // Story (6xxx)
    STORY_NOT_FOUND(NOT_FOUND, 6001, "스토리를 찾을 수 없습니다."),
    STORY_UPDATE_ACCESS_DENIED(FORBIDDEN, 6002, "스토리를 수정할 권한이 없습니다."),
    STORY_DELETE_ACCESS_DENIED(FORBIDDEN, 6003, "스토리를 삭제할 권한이 없습니다."),
    STORY_LIKE_ALREADY_EXISTS(CONFLICT, 6004, "이미 좋아요를 누른 스토리입니다."),
    STORY_LIKE_NOT_FOUND(NOT_FOUND, 6005, "좋아요 내역을 찾을 수 없습니다."),
    STORY_COMMENT_NOT_FOUND(NOT_FOUND, 6006, "댓글을 찾을 수 없습니다."),
    STORY_COMMENT_STORY_MISMATCH(BAD_REQUEST, 6007, "해당 스토리에 속한 댓글이 아닙니다."),
    STORY_COMMENT_REPLY_NOT_ALLOWED(BAD_REQUEST, 6008, "대댓글에는 답글을 등록할 수 없습니다."),
    STORY_COMMENT_CONTENT_INVALID(BAD_REQUEST, 6009, "댓글 내용이 올바르지 않습니다."),

    // Block / Report (7xxx)
    CANNOT_BLOCK_SELF(BAD_REQUEST, 7001, "자기 자신을 차단할 수 없습니다."),
    ALREADY_BLOCKED(CONFLICT, 7002, "이미 차단한 사용자입니다."),
    USER_BLOCKED(FORBIDDEN, 7003, "차단 관계에 있는 사용자입니다."),
    ALREADY_REPORTED(CONFLICT, 7004, "이미 신고한 대상입니다."),
    INVALID_REPORT_REASON(BAD_REQUEST, 7005, "신고 사유가 올바르지 않습니다."),
    REPORT_DESCRIPTION_REQUIRED(BAD_REQUEST, 7006, "기타 신고 사유를 입력해주세요."),
    CANNOT_REPORT_SELF(BAD_REQUEST, 7007, "자기 자신을 신고할 수 없습니다."),
    CANNOT_FOLLOW_BLOCKED_USER(HttpStatus.FORBIDDEN, 7008, "차단 관계인 사용자는 팔로우할 수 없습니다.");

    private final HttpStatus httpStatus;
    private final int code;
    private final String message;
}