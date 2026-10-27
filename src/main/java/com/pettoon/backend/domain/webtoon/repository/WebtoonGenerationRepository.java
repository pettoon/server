package com.pettoon.backend.domain.webtoon.repository;

import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface WebtoonGenerationRepository extends JpaRepository<WebtoonGeneration, Long> {

    /** from 이상 to 미만에 이미지 생성 API를 호출한 건수. 호출 전에 끝난 건(ai_requested_at이 NULL)은 세지 않는다. */
    long countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
            Long userId, LocalDateTime from, LocalDateTime to);
}
