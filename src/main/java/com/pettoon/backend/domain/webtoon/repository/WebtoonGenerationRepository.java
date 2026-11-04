package com.pettoon.backend.domain.webtoon.repository;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface WebtoonGenerationRepository extends JpaRepository<WebtoonGeneration, Long> {

    /** 내 생성 건만 조회한다. 남의 것이면 비어 있다. */
    Optional<WebtoonGeneration> findByIdAndUser_Id(Long id, Long userId);

    /** 상태를 바꾸기 전에 행을 잠그고 가져온다. 중단(D-3)과 작업의 호출 직전 확인이 서로 엇갈리지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from WebtoonGeneration g where g.id = :id and g.user.id = :userId")
    Optional<WebtoonGeneration> findByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from WebtoonGeneration g where g.id = :id")
    Optional<WebtoonGeneration> findByIdForUpdate(@Param("id") Long id);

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

    /**
     * 사용자의 반려동물 ID. 사용자당 1마리다. 반려동물 정보(컬럼)는 다른 API에서 바뀔 수 있어서
     * 만화 생성은 ID만 읽는다.
     */
    @Query("select p.id from Pet p where p.user.id = :userId")
    Optional<Long> findPetIdByUserId(@Param("userId") Long userId);

    /** 이 생성 건에서 이미 컷 수정(REVISION)을 했는지. 수정은 생성 건당 1회다. */
    boolean existsByParent_IdAndKind(Long parentId, String kind);

    /** 이 생성 건의 컷 수정 건들. 만화를 지울 때 수정본 파일도 함께 정리하려고 쓴다. */
    List<WebtoonGeneration> findByParent_Id(Long parentId);

    /** 오래 PROCESSING으로 남은 건. 서버가 재시작되어 작업이 사라진 경우다. */
    List<WebtoonGeneration> findByStatusAndCreatedAtBefore(String status, LocalDateTime before);

    /** 회원탈퇴 시 사용자의 모든 웹툰 생성 기록 조회 */
    List<WebtoonGeneration> findByUser_Id(Long userId);

    @Modifying
    @Query("DELETE FROM WebtoonGeneration g WHERE g.user.id = :userId")
    int deleteForWithdrawal(@Param("userId") Long userId);

    // 회원탈퇴 시 삭제 대상 생성 기록을 참조하는 부모 관계 해제
    @Modifying
    @Query(value = """
    UPDATE webtoon_generations
    SET parent_id = NULL
    WHERE parent_id IN (
        SELECT id
        FROM webtoon_generations
        WHERE user_id = :userId
    )
    """, nativeQuery = true)
    int unlinkParentsForWithdrawal(@Param("userId") Long userId);
}
