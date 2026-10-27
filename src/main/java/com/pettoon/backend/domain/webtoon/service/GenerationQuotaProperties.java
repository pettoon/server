package com.pettoon.backend.domain.webtoon.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 만화 생성 한도와 비용 제한. 이미지 생성 API를 실제로 호출한 건(ai_requested_at이 있는 건)만 센다.
 *
 * @param dailyLimit         하루(한국 시간 00:00 초기화) 한도
 * @param monthlyLimit       월(매월 1일 00:00 초기화) 한도. 컷 수정(재생성)도 포함
 * @param monthlyBudgetWon   서비스 전체 월 예산(원). 호출 건수 × 단가가 넘으면 새 생성을 막는다.
 * @param costPerCallWon     이미지 생성 1회 단가(원). 팀 테스트 결과 약 25원
 * @param rateLimitPerMinute 사용자당 1분 안에 만들기를 시도할 수 있는 횟수
 */
@ConfigurationProperties(prefix = "pettoon.generation")
public record GenerationQuotaProperties(
        @DefaultValue("2") int dailyLimit,
        @DefaultValue("20") int monthlyLimit,
        @DefaultValue("10000") int monthlyBudgetWon,
        @DefaultValue("25") int costPerCallWon,
        @DefaultValue("10") int rateLimitPerMinute
) {
}
