package com.pettoon.backend.global.ai;

import java.util.List;

public interface AnimalClassifier {

    /**
     * 가로:세로 2:1 사진 3장을 세로로 합친 JPEG를 판별해, 위에서부터 컷 순서대로 결과 3개를 돌려준다.
     *
     * @throws AiCallException 호출에 실패했거나 응답을 읽을 수 없을 때
     */
    List<PhotoCategory> classify(byte[] mergedJpeg);
}
