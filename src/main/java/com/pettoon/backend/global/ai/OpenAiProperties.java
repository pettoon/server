package com.pettoon.backend.global.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * OpenAI 호출 설정. apiKey는 환경변수 OPENAI_API_KEY에서만 받는다. (저장소·yaml에 키를 넣지 않는다)
 *
 * @param baseUrl        API 주소. 테스트에서 가짜 서버로 바꿀 때 쓴다.
 * @param imageModel     이미지 생성 모델 (/v1/images/edits)
 * @param classifyModel  동물 판별 모델 (/v1/chat/completions)
 * @param timeoutSeconds 호출 한 번의 제한 시간
 * @param moderationModel 상황 설명 검사 모델 (/v1/moderations)
 */
@ConfigurationProperties(prefix = "pettoon.openai")
public record OpenAiProperties(
        String apiKey,
        @DefaultValue("https://api.openai.com") String baseUrl,
        @DefaultValue("gpt-image-2.5-flare") String imageModel,
        @DefaultValue("gpt-6-luna") String classifyModel,
        @DefaultValue("120") int timeoutSeconds,
        @DefaultValue("omni-moderation-latest") String moderationModel
) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** 로그에 키가 찍히지 않도록 가린다. */
    @Override
    public String toString() {
        return "OpenAiProperties[baseUrl=" + baseUrl + ", imageModel=" + imageModel
                + ", classifyModel=" + classifyModel + ", apiKey=" + (hasApiKey() ? "****" : "(none)") + "]";
    }
}
