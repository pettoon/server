
package com.pettoon.backend.domain.report.repository;

import com.pettoon.backend.domain.report.entity.Report;
import com.pettoon.backend.domain.report.entity.ReportTargetType;
import com.pettoon.backend.domain.report.entity.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

    // 같은 사용자가 같은 대상을 이미 신고했는지 확인
    boolean existsByReporter_IdAndTargetTypeAndTargetId(
            Long reporterId,
            ReportTargetType targetType,
            Long targetId
    );

    // 운영자 신고 목록 조회
    Page<Report> findByStatus(
            ReportStatus status,
            Pageable pageable
    );

    // 회원탈퇴 시 신고자 기준 신고 내역 조회 및 처리
    Page<Report> findByReporter_Id(
            Long reporterId,
            Pageable pageable
    );

    @Modifying
    @Query("""
    DELETE FROM Report r
    WHERE r.reporter.id = :userId
       OR (r.targetType = :targetType AND r.targetId = :userId)
""")
    void deleteUserReportsForWithdrawal(
            @Param("userId") Long userId,
            @Param("targetType") ReportTargetType targetType
    );

    @Modifying
    @Query(value = """
    DELETE FROM reports
    WHERE
        (target_type = 'STORY'
         AND target_id IN (
             SELECT s.id
             FROM stories s
             WHERE s.user_id = :userId
         ))
        OR
        (target_type = 'COMMENT'
         AND target_id IN (
             SELECT c.id
             FROM story_comments c
             WHERE c.user_id = :userId
                OR c.story_id IN (
                    SELECT s.id
                    FROM stories s
                    WHERE s.user_id = :userId
                )
         ))
    """, nativeQuery = true)
    int deleteContentReportsForWithdrawal(
            @Param("userId") Long userId
    );
}
