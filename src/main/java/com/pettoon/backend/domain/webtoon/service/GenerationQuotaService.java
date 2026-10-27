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
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime nextMonthStart = monthStart.plusMonths(1);

        return new GenerationQuotaResponse(
                window(userId, today.atStartOfDay(), tomorrowStart, properties.dailyLimit()),
                window(userId, monthStart, nextMonthStart, properties.monthlyLimit()));
    }

    private QuotaWindowResponse window(Long userId, LocalDateTime from, LocalDateTime resetAt, int limit) {
        long used = generationRepository
                .countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(userId, from, resetAt);
        return new QuotaWindowResponse(
                limit,
                used,
                Math.max(0, limit - used),
                DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(resetAt.atZone(clock.getZone())));
    }
}
