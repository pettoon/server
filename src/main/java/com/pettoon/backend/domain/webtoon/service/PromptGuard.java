package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.global.ai.AiCallException;
import com.pettoon.backend.global.ai.TextModerator;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 만화 생성(D-1)과 컷 수정(E-1)의 상황 설명을, 이미지 생성 비용을 쓰기 전에 검사한다.
 *
 * <p>모델이 실제로 받는 글(PromptSanitizer로 정리한 글)을 검사해서, 보이지 않는 문자 등으로 검사를 피하지 못하게 한다.
 * 검사 호출 자체가 실패하면 생성을 막지 않고 경고만 남긴다. 이미지 모델에도 자체 안전 필터가 있고,
 * OpenAI 장애 때 만화 생성 전체가 멈추지 않게 하려는 선택이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PromptGuard {

    private final TextModerator moderator;

    public void check(Long userId, String text) {
        String plain = PromptSanitizer.plain(text);
        if (plain.isEmpty()) {
            return;
        }

        TextModerator.ModerationResult result;
        try {
            result = moderator.moderate(plain);
        } catch (AiCallException e) {
            log.warn("상황 설명 검사에 실패해 검사 없이 진행합니다. userId={} reason={}", userId, e.getMessage());
            return;
        }

        if (result.flagged()) {
            // 사용자가 쓴 원문은 로그에 남기지 않고 걸린 항목만 남긴다
            log.warn("부적절한 상황 설명을 거절했습니다. userId={} categories={}", userId, result.categories());
            throw new CustomException(CustomErrorCode.INAPPROPRIATE_PROMPT);
        }
    }
}
