package com.pettoon.backend.global.ai;

import lombok.Getter;

/** OpenAI 호출 실패. 키나 요청 본문은 메시지에 넣지 않는다. */
@Getter
public class AiCallException extends RuntimeException {

    /** HTTP 상태 코드. 응답을 받지 못한 경우(제한 시간 등)는 0 */
    private final int status;

    /** 안전 정책으로 거부된 요청인지 */
    private final boolean contentRejected;

    public AiCallException(String message, int status, boolean contentRejected) {
        super(message);
        this.status = status;
        this.contentRejected = contentRejected;
    }

    public AiCallException(String message, Throwable cause) {
        super(message, cause);
        this.status = 0;
        this.contentRejected = false;
    }
}
