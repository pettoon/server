package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GenerationRecoveryTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-28T05:30:00Z"), ZoneId.of("Asia/Seoul"));

    @Mock
    private WebtoonGenerationRepository generationRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    @Test
    void 오래_처리_중인_건은_10분_기준으로_실패로_바꾼다() {
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        WebtoonGeneration stale = WebtoonGeneration.create(mock(User.class), mock(Pet.class), null, "LINE_ART",
                List.of("a", "b", "c"), LocalDate.of(2026, 10, 28), LocalDateTime.of(2026, 10, 28, 14, 0));
        when(generationRepository.findByStatusAndCreatedAtBefore("PROCESSING", LocalDateTime.of(2026, 10, 28, 14, 20)))
                .thenReturn(List.of(stale));

        new GenerationRecovery(generationRepository, CLOCK, transactionManager).failStaleGenerations();

        assertThat(stale.getStatus()).isEqualTo("FAILED");
        assertThat(stale.getErrorMessage()).isEqualTo(GenerationJobRunner.MESSAGE_FAILED);
    }

    @Test
    void 정리에_실패해도_서버_시작을_막지_않는다() {
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(generationRepository.findByStatusAndCreatedAtBefore(any(), any()))
                .thenThrow(new IllegalStateException("table missing"));

        assertThatCode(() -> new GenerationRecovery(generationRepository, CLOCK, transactionManager)
                .failStaleGenerations()).doesNotThrowAnyException();
    }
}
