package com.pettoon.backend.domain.webtoon.repository;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface WebtoonGenerationRepository extends JpaRepository<WebtoonGeneration, Long> {

    /** from 이상 to 미만에 이미지 생성 API를 호출한 건수. 호출 전에 끝난 건(ai_requested_at이 NULL)은 세지 않는다. */
    long countByUser_IdAndAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(
            Long userId, LocalDateTime from, LocalDateTime to);

    /** 모든 사용자의 호출 건수. 서비스 전체 월 예산 계산에 쓴다. */
    long countByAiRequestedAtGreaterThanEqualAndAiRequestedAtLessThan(LocalDateTime from, LocalDateTime to);

    /**
     * 사용자 행을 잠근다. 같은 사용자의 동시 요청이 한도를 넘지 않도록, 건수를 확인하기 전에 호출한다.
     * 트랜잭션이 끝나면 풀린다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :userId")
    Optional<User> findUserForUpdate(@Param("userId") Long userId);

    /** 오래 PROCESSING으로 남은 건. 서버가 재시작되어 작업이 사라진 경우다. */
    List<WebtoonGeneration> findByStatusAndCreatedAtBefore(String status, LocalDateTime before);
}
