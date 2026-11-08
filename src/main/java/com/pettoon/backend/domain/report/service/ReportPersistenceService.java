package com.pettoon.backend.domain.report.service;

import com.pettoon.backend.domain.report.entity.Report;
import com.pettoon.backend.domain.report.entity.ReportReason;
import com.pettoon.backend.domain.report.entity.ReportTargetType;
import com.pettoon.backend.domain.report.repository.ReportRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReportPersistenceService {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;

    @Transactional
    public void saveReport(
            Long loginUserId,
            ReportTargetType targetType,
            Long targetId,
            ReportReason reason,
            String description
    ) {
        User reporter = userRepository.findById(loginUserId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.USER_NOT_FOUND
                ));

        reportRepository.saveAndFlush(
                Report.create(
                        reporter,
                        targetType,
                        targetId,
                        reason,
                        description
                )
        );
    }
}