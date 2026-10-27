package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.dto.GenerationQuotaResponse;
import com.pettoon.backend.domain.webtoon.dto.QuotaWindowResponse;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GenerationQuotaService {

    private final WebtoonGenerationRepository generationRepository;
    private final GenerationQuotaProperties properties;
    private final Clock clock;

    public GenerationQuotaResponse getQuota(Long userId) {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();
        LocalDateTime nextMonthStart = today.withDayOfMonth(1).atStartOfDay().plusMonths(1);

        return new GenerationQuotaResponse(
                window(usedToday(userId), tomorrowStart, properties.dailyLimit()),
                window(usedThisMonth(userId), nextMonthStart, properties.monthlyLimit()));
    }

    /** 오늘(한국 시간) 이미지 생성 API를 호출한 건수 */
    public long usedToday(Long userId) {
        LocalDate today = LocalDate.now(clock);
        return generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                userId, today.atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    /** 이번 달(한국 시간) 이미지 생성 API를 호출한 건수 */
    public long usedThisMonth(Long userId) {
        LocalDateTime monthStart = LocalDate.now(clock).withDayOfMonth(1).atStartOfDay();
        return generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                userId, monthStart, monthStart.plusMonths(1));
    }

    private QuotaWindowResponse window(long used, LocalDateTime resetAt, int limit) {
        return new QuotaWindowResponse(
                limit,
                used,
                Math.max(0, limit - used),
                DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(resetAt.atZone(clock.getZone())));
    }
}
