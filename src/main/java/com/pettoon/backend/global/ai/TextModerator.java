package com.pettoon.backend.global.ai;

import java.util.List;

/** 사용자가 쓴 글이 유해한지(성적·폭력·혐오 등) 검사한다. */
public interface TextModerator {

    /**
     * @throws AiCallException 호출에 실패했거나 응답을 읽을 수 없을 때
     */
    ModerationResult moderate(String text);

    /**
     * @param flagged    하나라도 걸렸는지
     * @param categories 걸린 항목 이름(예: violence, sexual). 걸린 것이 없으면 빈 목록
     */
    record ModerationResult(boolean flagged, List<String> categories) {
    }
}
