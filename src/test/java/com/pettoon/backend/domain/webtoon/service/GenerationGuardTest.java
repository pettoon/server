package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GenerationGuardTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime OCT_1 = LocalDateTime.of(2026, 10, 1, 0, 0);
    private static final LocalDateTime NOV_1 = LocalDateTime.of(2026, 11, 1, 0, 0);

    @Mock
    private WebtoonGenerationRepository generationRepository;

    /** 테스트가 시각을 앞으로 돌릴 수 있는 시계 */
    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-10-28T05:30:00Z");

        void advanceSeconds(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return KST;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private GenerationGuard guard(MutableClock clock) {
        return new GenerationGuard(generationRepository, new GenerationQuotaProperties(2, 20, 10000, 25, 10), clock);
    }

    private static void assertCode(Runnable action, CustomErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CustomException.class, e ->
                assertThat(e.getCustomErrorCode()).isEqualTo(code));
    }

    @Test
    void 한_사용자가_1분에_10번까지만_시도할_수_있다() {
        MutableClock clock = new MutableClock();
        GenerationGuard guard = guard(clock);

        for (int i = 0; i < 10; i++) {
            guard.checkRate(1L);
        }
        assertCode(() -> guard.checkRate(1L), CustomErrorCode.RATE_LIMITED);

        // 다른 사용자는 영향이 없다
        assertThatCode(() -> guard.checkRate(2L)).doesNotThrowAnyException();
    }

    @Test
    void 일분이_지나면_다시_시도할_수_있다() {
        MutableClock clock = new MutableClock();
        GenerationGuard guard = guard(clock);
        for (int i = 0; i < 10; i++) {
            guard.checkRate(1L);
        }

        clock.advanceSeconds(30);
        assertCode(() -> guard.checkRate(1L), CustomErrorCode.RATE_LIMITED);

        clock.advanceSeconds(31);
        assertThatCode(() -> guard.checkRate(1L)).doesNotThrowAnyException();
    }

    @Test
    void 예산_안이면_통과하고_예산에_닿으면_503이다() {
        GenerationGuard guard = guard(new MutableClock());

        // 399건 x 25원 = 9,975원 (80%를 넘었지만 예산 안)
        when(generationRepository.countByAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(OCT_1, NOV_1))
                .thenReturn(399L);
        assertThatCode(guard::checkBudget).doesNotThrowAnyException();

        // 400건 x 25원 = 10,000원
        when(generationRepository.countByAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(OCT_1, NOV_1))
                .thenReturn(400L);
        assertCode(guard::checkBudget, CustomErrorCode.SERVICE_BUDGET_EXCEEDED);
        assertCode(guard::checkBudget, CustomErrorCode.SERVICE_BUDGET_EXCEEDED);
    }

    @Test
    void 월이_바뀌면_그_달_건수로_다시_센다() {
        MutableClock clock = new MutableClock();
        GenerationGuard guard = guard(clock);
        when(generationRepository.countByAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(OCT_1, NOV_1))
                .thenReturn(500L);
        assertCode(guard::checkBudget, CustomErrorCode.SERVICE_BUDGET_EXCEEDED);

        // 11월 2일
        clock.advanceSeconds(Instant.parse("2026-11-02T05:30:00Z").getEpochSecond()
                - Instant.parse("2026-10-28T05:30:00Z").getEpochSecond());
        when(generationRepository.countByAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                NOV_1, LocalDateTime.of(2026, 12, 1, 0, 0))).thenReturn(0L);

        assertThatCode(guard::checkBudget).doesNotThrowAnyException();
    }
}
