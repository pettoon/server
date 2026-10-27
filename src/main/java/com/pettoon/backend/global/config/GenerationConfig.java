package com.pettoon.backend.global.config;

import com.pettoon.backend.domain.webtoon.service.GenerationQuotaProperties;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(GenerationQuotaProperties.class)
public class GenerationConfig {

    /** 하루·월 한도와 기록 날짜는 한국 시간 기준이다. 서버(EC2) 시간대와 상관없이 이 시계를 쓴다. */
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
