package com.pettoon.backend.global.ai;

import java.util.List;

public interface ImageGenerator {

    /** edit에 보낼 이미지 한 장. filename과 mimeType은 업로드 형식에 쓴다. */
    record EditImage(String filename, String mimeType, byte[] content) {
    }

    /**
     * 합친 사진과 프롬프트로 세로 3컷 만화 이미지(PNG) 1장을 만든다. 호출 1회에 비용이 나가므로 재시도하지 않는다.
     *
     * @throws AiCallException 호출에 실패했거나 응답을 읽을 수 없을 때
     */
    byte[] generate(byte[] mergedJpeg, String prompt);

    /**
     * 이미지 한 장 이상과 프롬프트로 결과 이미지(PNG) 1장을 만든다. 첫 번째 이미지가 고칠 대상이고, 나머지는 참고 이미지다.
     * 한 컷만 다시 만들 때(E-1) 완성된 3컷 이미지와 그 컷의 원본 사진을 함께 보낸다.
     *
     * @throws AiCallException 호출에 실패했거나 응답을 읽을 수 없을 때
     */
    byte[] edit(List<EditImage> images, String prompt);
}
