package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.dto.GenerationQuotaResponse;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GenerationQuotaServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Mock
    private WebtoonGenerationRepository generationRepository;

    @Mock
    private UserRepository userRepository;

    private GenerationQuotaService service(Instant now) {
        return new GenerationQuotaService(generationRepository, new GenerationQuotaProperties(2, 20, 10000, 25, 10),
                Clock.fixed(now, KST), userRepository);
    }

    @Test
    void 오늘과_이번_달의_사용량_남은_횟수_초기화_시각을_돌려준다() {
        // 2026-10-28 14:30 KST
        GenerationQuotaService service = service(Instant.parse("2026-10-28T05:30:00Z"));
        when(generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                1L, LocalDateTime.of(2026, 10, 28, 0, 0), LocalDateTime.of(2026, 10, 29, 0, 0))).thenReturn(1L);
        when(generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                1L, LocalDateTime.of(2026, 10, 1, 0, 0), LocalDateTime.of(2026, 11, 1, 0, 0))).thenReturn(7L);

        GenerationQuotaResponse quota = service.getQuota(1L);

        assertThat(quota.daily().limit()).isEqualTo(2);
        assertThat(quota.daily().used()).isEqualTo(1);
        assertThat(quota.daily().remaining()).isEqualTo(1);
        assertThat(quota.daily().resetAt()).isEqualTo("2026-10-29T00:00:00+09:00");
        assertThat(quota.monthly().limit()).isEqualTo(20);
        assertThat(quota.monthly().used()).isEqualTo(7);
        assertThat(quota.monthly().remaining()).isEqualTo(13);
        assertThat(quota.monthly().resetAt()).isEqualTo("2026-11-01T00:00:00+09:00");
    }

    @Test
    void 한국_시간_기준이라_UTC로는_전날이어도_한국_날짜로_센다() {
        // 2026-12-31 16:00 UTC = 2027-01-01 01:00 KST. 하루는 1/1, 월은 1월
        GenerationQuotaService service = service(Instant.parse("2026-12-31T16:00:00Z"));
        when(generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                1L, LocalDateTime.of(2027, 1, 1, 0, 0), LocalDateTime.of(2027, 1, 2, 0, 0))).thenReturn(0L);
        when(generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                1L, LocalDateTime.of(2027, 1, 1, 0, 0), LocalDateTime.of(2027, 2, 1, 0, 0))).thenReturn(0L);

        GenerationQuotaResponse quota = service.getQuota(1L);

        assertThat(quota.daily().resetAt()).isEqualTo("2027-01-02T00:00:00+09:00");
        assertThat(quota.monthly().resetAt()).isEqualTo("2027-02-01T00:00:00+09:00");
    }

    @Test
    void 한도를_넘어도_남은_횟수는_0이다() {
        GenerationQuotaService service = service(Instant.parse("2026-10-28T05:30:00Z"));
        when(generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                1L, LocalDateTime.of(2026, 10, 28, 0, 0), LocalDateTime.of(2026, 10, 29, 0, 0))).thenReturn(3L);
        when(generationRepository.countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
                1L, LocalDateTime.of(2026, 10, 1, 0, 0), LocalDateTime.of(2026, 11, 1, 0, 0))).thenReturn(20L);

        GenerationQuotaResponse quota = service.getQuota(1L);

        assertThat(quota.daily().remaining()).isZero();
        assertThat(quota.monthly().remaining()).isZero();
    }

    @Test
    void 검수_계정은_한도가_없는_값으로_돌려주고_사용량을_세지_않는다() {
        GenerationQuotaService service = service(Instant.parse("2026-10-28T05:30:00Z"));
        User reviewer = org.mockito.Mockito.mock(User.class);
        when(reviewer.isReviewAccount()).thenReturn(true);
        when(userRepository.findById(9L)).thenReturn(java.util.Optional.of(reviewer));

        GenerationQuotaResponse quota = service.getQuota(9L);

        assertThat(quota.daily().limit()).isEqualTo(GenerationQuotaService.UNLIMITED);
        assertThat(quota.daily().remaining()).isEqualTo(GenerationQuotaService.UNLIMITED);
        assertThat(quota.daily().resetAt()).isEqualTo("2026-10-29T00:00:00+09:00");
        assertThat(quota.monthly().remaining()).isEqualTo(GenerationQuotaService.UNLIMITED);
        org.mockito.Mockito.verifyNoInteractions(generationRepository);
    }
}
