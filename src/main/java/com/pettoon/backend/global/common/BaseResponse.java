package com.pettoon.backend.global.common;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.pettoon.backend.global.exception.CustomErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

@Getter
@JsonPropertyOrder({"success", "code", "message", "data"})
public class BaseResponse<T> {

    @Schema(description = "성공 여부", example = "true")
    private final boolean success;

    @Schema(description = "성공이면 200, 실패면 오류 코드(1xxx 공통, 2xxx 인증, 3xxx 반려동물, 4xxx 만화, 5xxx 앨범)", example = "200")
    private final int code;

    @Schema(description = "결과 메시지", example = "요청에 성공했습니다.")
    private final String message;

    @Schema(description = "응답 데이터. 실패하면 null이거나 오류 상세")
    private final T data;

    private BaseResponse(boolean success, int code, String message, T data) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> BaseResponse<T> success(T data) {
        return new BaseResponse<>(true, 200, "요청에 성공했습니다.", data);
    }

    public static <T> BaseResponse<T> success(String message, T data) {
        return new BaseResponse<>(true, 200, message, data);
    }

    public static <T> BaseResponse<T> fail(CustomErrorCode customErrorCode) {
        return new BaseResponse<>(
                false,
                customErrorCode.getCode(),
                customErrorCode.getMessage(),
                null
        );
    }

    public static <T> BaseResponse<T> fail(int code, String message) {
        return new BaseResponse<>(false, code, message, null);
    }

    public static <T> BaseResponse<T> fail(CustomErrorCode customErrorCode, T data) {
        return new BaseResponse<>(
                false,
                customErrorCode.getCode(),
                customErrorCode.getMessage(),
                data
        );
    }
}