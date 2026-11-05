package com.pettoon.backend.global.config;

import com.pettoon.backend.domain.auth.service.ReviewLoginProperties;
import com.pettoon.backend.domain.webtoon.service.GenerationQuotaProperties;
import com.pettoon.backend.global.ai.OpenAiProperties;
import java.time.Clock;
import java.time.ZoneId;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableConfigurationProperties({GenerationQuotaProperties.class, OpenAiProperties.class, ReviewLoginProperties.class})
public class GenerationConfig {

    /** 하루·월 한도와 기록 날짜는 한국 시간 기준이다. 서버(EC2) 시간대와 상관없이 이 시계를 쓴다. */
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }

    /**
     * 만화 생성 작업용 스레드. 개발서버 메모리(2GiB)를 생각해 동시에 2건만 처리하고 대기는 10건까지 받는다.
     * 가득 차면 요청을 거절한다(GENERATION_BUSY).
     */
    @Bean(name = "generationExecutor")
    public ThreadPoolTaskExecutor generationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(10);
        executor.setThreadNamePrefix("generation-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
