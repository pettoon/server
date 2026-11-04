package com.pettoon.backend.global.exception;

import com.pettoon.backend.global.common.BaseResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Custom Exception
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<BaseResponse<Object>> handleCustomException(
            CustomException e,
            HttpServletRequest request
    ) {
        CustomErrorCode errorCode = e.getCustomErrorCode();

        log.warn("CustomException - url: {}, method: {}, status: {}, code: {}",
                request.getRequestURI(),
                request.getMethod(),
                errorCode.getHttpStatus(),
                errorCode.getCode());

        BaseResponse<Object> body = e.getData() != null
                ? BaseResponse.fail(errorCode, e.getData())
                : BaseResponse.fail(errorCode.getCode(), e.getMessage());
        return ResponseEntity.status(errorCode.getHttpStatus()).body(body);
    }

    // @Valid Exception
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse<List<FieldErrorDetail>>> handleValidException(
            MethodArgumentNotValidException e,
            HttpServletRequest request
    ) {
        List<FieldErrorDetail> errors = e.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new FieldErrorDetail(
                        error.getField(),
                        error.getDefaultMessage()
                ))
                .toList();

        log.warn("ValidationException - url: {}, method: {}, invalidFields: {}",
                request.getRequestURI(),
                request.getMethod(),
                errors.stream().map(FieldErrorDetail::field).toList());

        return buildResponseEntity(CustomErrorCode.INVALID_INPUT, errors);
    }

    // 쿼리 파라미터 누락·형식 오류, 읽을 수 없는 요청 본문은 400으로 응답한다
    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<BaseResponse<Void>> handleBadRequest(
            Exception e,
            HttpServletRequest request
    ) {
        log.warn("BadRequest - url: {}, method: {}, exceptionType: {}",
                request.getRequestURI(),
                request.getMethod(),
                e.getClass().getSimpleName());

        return buildResponseEntity(CustomErrorCode.INVALID_INPUT);
    }

    // 기타 Exception
    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Void>> handleException(
            Exception e,
            HttpServletRequest request
    ) {
        log.error("UnhandledException - url: {}, method: {}, exceptionType: {}",
                request.getRequestURI(),
                request.getMethod(),
                e.getClass().getSimpleName(),
                e);

        return buildResponseEntity(CustomErrorCode.INTERNAL_SERVER_ERROR);
    }

    // 공통 응답 생성
    private ResponseEntity<BaseResponse<Void>> buildResponseEntity(
            CustomErrorCode errorCode
    ) {
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(BaseResponse.fail(errorCode));
    }

    private <T> ResponseEntity<BaseResponse<T>> buildResponseEntity(
            CustomErrorCode errorCode,
            T data
    ) {
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(BaseResponse.fail(errorCode, data));
    }

    // Validation 오류 상세 정보
    public record FieldErrorDetail(String field, String message) {
    }
}