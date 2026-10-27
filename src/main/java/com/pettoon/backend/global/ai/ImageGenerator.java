package com.pettoon.backend.global.ai;

public interface ImageGenerator {

    /**
     * 합친 사진과 프롬프트로 세로 3컷 만화 이미지(PNG) 1장을 만든다. 호출 1회에 비용이 나가므로 재시도하지 않는다.
     *
     * @throws AiCallException 호출에 실패했거나 응답을 읽을 수 없을 때
     */
    byte[] generate(byte[] mergedJpeg, String prompt);
}
