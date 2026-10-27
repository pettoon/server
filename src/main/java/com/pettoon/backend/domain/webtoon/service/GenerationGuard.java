package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 비용이 나가는 AI 호출 앞에서 막는 두 가지: 사용자별 단시간 호출 제한과 서비스 전체 월 예산.
 * 서버가 한 대라는 가정의 메모리 방식이다. 서버를 늘리면 공유 저장소(예: Redis)가 필요하다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GenerationGuard {

    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);
    private static final double WARN_RATIO = 0.8;

    private final WebtoonGenerationRepository generationRepository;
    private final GenerationQuotaProperties properties;
    private final Clock clock;

    private final Map<Long, Deque<Instant>> attempts = new ConcurrentHashMap<>();
    private volatile YearMonth warnedAt80;
    private volatile YearMonth warnedAt100;

    /** 시도 한 번을 기록한다. 1분에 한도를 넘으면 429. 동물 판별에서 거부된 요청도 센다. */
    public void checkRate(Long userId) {
        Instant now = clock.instant();
        Deque<Instant> window = attempts.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(now.minus(RATE_WINDOW))) {
                window.pollFirst();
            }
            if (window.size() >= properties.rateLimitPerMinute()) {
                throw new CustomException(CustomErrorCode.RATE_LIMITED);
            }
            window.addLast(now);
        }
    }

    /** 이번 달 호출 건수 × 단가가 예산에 닿으면 503. 80%와 100%에 처음 닿을 때 WARN 로그를 남긴다. */
    public void checkBudget() {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        long calls = generationRepository.countByAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                monthStart, monthStart.plusMonths(1));
        long spent = calls * properties.costPerCallWon();
        int budget = properties.monthlyBudgetWon();
        YearMonth month = YearMonth.from(today);

        if (spent >= budget) {
            if (!month.equals(warnedAt100)) {
                warnedAt100 = month;
                log.warn("[BUDGET] 이번 달 예산을 모두 썼습니다. 새 생성을 막습니다. calls={} spent={}원 budget={}원",
                        calls, spent, budget);
            }
            throw new CustomException(CustomErrorCode.SERVICE_BUDGET_EXCEEDED);
        }
        if (spent >= budget * WARN_RATIO && !month.equals(warnedAt80)) {
            warnedAt80 = month;
            log.warn("[BUDGET] 이번 달 예산의 80%에 도달했습니다. calls={} spent={}원 budget={}원", calls, spent, budget);
        }
    }
}
