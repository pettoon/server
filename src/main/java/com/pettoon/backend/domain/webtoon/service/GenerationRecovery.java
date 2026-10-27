package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서버가 꺼지면서 작업이 사라져 계속 PROCESSING으로 남은 생성 건을 시작할 때 FAILED로 바꾼다.
 * 이미지 생성 호출 제한 시간이 2분이라, 10분 넘게 PROCESSING이면 사라진 작업으로 본다.
 * 정리에 실패해도 서버 시작은 막지 않는다.
 */
@Slf4j
@Component
public class GenerationRecovery {

    private static final Duration STALE_AFTER = Duration.ofMinutes(10);

    private final WebtoonGenerationRepository generationRepository;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public GenerationRecovery(WebtoonGenerationRepository generationRepository,
                              Clock clock,
                              PlatformTransactionManager transactionManager) {
        this.generationRepository = generationRepository;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void failStaleGenerations() {
        try {
            Integer count = transaction.execute(status -> {
                List<WebtoonGeneration> stale = generationRepository.findByStatusAndCreatedAtBefore(
                        WebtoonGeneration.PROCESSING, LocalDateTime.now(clock).minus(STALE_AFTER));
                stale.forEach(generation -> generation.markFailed(GenerationJobRunner.MESSAGE_FAILED));
                return stale.size();
            });
            if (count != null && count > 0) {
                log.warn("오래 처리 중이던 생성 건 {}개를 실패로 바꿨습니다.", count);
            }
        } catch (RuntimeException e) {
            log.error("오래 처리 중이던 생성 건을 정리하지 못했습니다.", e);
        }
    }
}
