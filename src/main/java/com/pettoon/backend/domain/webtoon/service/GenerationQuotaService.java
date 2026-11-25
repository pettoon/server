package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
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

    /** 한도가 없는 계정(스토어 검수 계정)에게 보여 주는 한도·남은 횟수. 앱이 숫자로 받아도 되도록 충분히 큰 값을 쓴다. */
    public static final int UNLIMITED = 9999;

    private final WebtoonGenerationRepository generationRepository;
    private final GenerationQuotaProperties properties;
    private final Clock clock;
    private final UserRepository userRepository;

    public GenerationQuotaResponse getQuota(Long userId) {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();
        LocalDateTime nextMonthStart = today.withDayOfMonth(1).atStartOfDay().plusMonths(1);

        boolean unlimited = userRepository.findById(userId).map(User::isReviewAccount).orElse(false);
        if (unlimited) {
            return new GenerationQuotaResponse(
                    unlimitedWindow(tomorrowStart),
                    unlimitedWindow(nextMonthStart));
        }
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

    private QuotaWindowResponse unlimitedWindow(LocalDateTime resetAt) {
        return new QuotaWindowResponse(UNLIMITED, 0, UNLIMITED,
                DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(resetAt.atZone(clock.getZone())));
    }

    private QuotaWindowResponse window(long used, LocalDateTime resetAt, int limit) {
        return new QuotaWindowResponse(
                limit,
                used,
                Math.max(0, limit - used),
                DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(resetAt.atZone(clock.getZone())));
    }
}
