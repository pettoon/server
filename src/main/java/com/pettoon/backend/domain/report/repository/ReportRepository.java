
package com.pettoon.backend.domain.report.repository;

import com.pettoon.backend.domain.report.entity.Report;
import com.pettoon.backend.domain.report.entity.ReportTargetType;
import com.pettoon.backend.domain.report.entity.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
