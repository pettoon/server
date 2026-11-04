
package com.pettoon.backend.domain.notification.repository;

import com.pettoon.backend.domain.notification.entity.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    @Query("""
            SELECT n
            FROM Notification n
            JOIN FETCH n.actor
            WHERE n.recipient.id = :userId
              AND (:cursor IS NULL OR n.id < :cursor)
            ORDER BY n.id DESC
            """)
    List<Notification> findMyNotifications(
            @Param("userId") Long userId,
            @Param("cursor") Long cursor,
            Pageable pageable
    );

    // 회원탈퇴 시 관련 알림 삭제
    @Modifying
    @Query("""
            DELETE FROM Notification n
            WHERE n.recipient.id = :userId
               OR n.actor.id = :userId
               OR n.story.id IN (
                   SELECT s.id
                   FROM Story s
                   WHERE s.user.id = :userId
               )
            """)
    int deleteForWithdrawal(@Param("userId") Long userId);
}
