package com.pettoon.backend.domain.webtoon.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 만화 생성 한도. 이미지 생성 API를 실제로 호출한 건(ai_requested_at이 있는 건)만 센다.
 *
 * @param dailyLimit   하루(한국 시간 00:00 초기화) 한도
 * @param monthlyLimit 월(매월 1일 00:00 초기화) 한도. 컷 수정(재생성)도 포함
 */
@ConfigurationProperties(prefix = "pettoon.generation")
public record GenerationQuotaProperties(
        @DefaultValue("2") int dailyLimit,
        @DefaultValue("20") int monthlyLimit
) {
}
