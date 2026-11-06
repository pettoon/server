
package com.pettoon.backend.domain.report.service;

import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.report.dto.ReportCreateRequest;
import com.pettoon.backend.domain.report.entity.Report;
import com.pettoon.backend.domain.report.entity.ReportReason;
import com.pettoon.backend.domain.report.entity.ReportTargetType;
import com.pettoon.backend.domain.report.repository.ReportRepository;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final StoryRepository storyRepository;
    private final StoryCommentRepository storyCommentRepository;
    private final ReportPersistenceService reportPersistenceService;
    private final UserBlockRepository userBlockRepository;

    public void reportUser(
            Long loginUserId,
            Long targetUserId,
            ReportCreateRequest request
    ) {
        if (loginUserId.equals(targetUserId)) {
            throw new CustomException(CustomErrorCode.CANNOT_REPORT_SELF);
        }

        if (!userRepository.existsById(targetUserId)) {
            throw new CustomException(CustomErrorCode.USER_NOT_FOUND);
        }

        createReport(
                loginUserId,
                ReportTargetType.USER,
                targetUserId,
                request
        );
    }

    public void reportStory(
            Long loginUserId,
            Long storyId,
            ReportCreateRequest request
    ) {
        // 신고 대상 스토리 존재 여부 확인
        if (!storyRepository.existsById(storyId)) {
            throw new CustomException(
                    CustomErrorCode.STORY_NOT_FOUND
            );
        }

        createReport(
                loginUserId,
                ReportTargetType.STORY,
                storyId,
                request
        );
    }

    public void reportComment(
            Long loginUserId,
            Long commentId,
            ReportCreateRequest request
    ) {
        // 신고 대상 댓글 존재 여부 확인
        if (!storyCommentRepository.existsById(commentId)) {
            throw new CustomException(
                    CustomErrorCode.STORY_COMMENT_NOT_FOUND
            );
        }

        createReport(
                loginUserId,
                ReportTargetType.COMMENT,
                commentId,
                request
        );
    }

    private void createReport(
            Long loginUserId,
            ReportTargetType targetType,
            Long targetId,
            ReportCreateRequest request
    ) {
        if (request.reason() == ReportReason.OTHER
                && (request.description() == null
                || request.description().isBlank())) {
            throw new CustomException(
                    CustomErrorCode.REPORT_DESCRIPTION_REQUIRED
            );
        }

        if (reportRepository.existsByReporter_IdAndTargetTypeAndTargetId(
                loginUserId,
                targetType,
                targetId
        )) {
            throw new CustomException(
                    CustomErrorCode.ALREADY_REPORTED
            );
        }

        try {
            reportPersistenceService.saveReport(
                    loginUserId,
                    targetType,
                    targetId,
                    request.reason(),
                    request.description()
            );
        } catch (DataIntegrityViolationException e) {
            if (isDuplicateReportConstraint(e)) {
                throw new CustomException(CustomErrorCode.ALREADY_REPORTED);
            }
            throw e;
        }
    }

    private boolean isDuplicateReportConstraint(Throwable exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException constraintException
                    && "uk_reports_reporter_target".equals(constraintException.getConstraintName())) {
                return true;
            }
            cause = cause.getCause();
        }

        return false;
    }
}
