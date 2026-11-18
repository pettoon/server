
package com.pettoon.backend.domain.notification.entity;

import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "notifications",
        indexes = {
                @Index(
                        name = "idx_notifications_recipient_id",
                        columnList = "recipient_id, id DESC"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id", nullable = false)
    private User actor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "story_id")
    private Story story;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private NotificationType type;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "body", columnDefinition = "TEXT")
    private String body;

    public static Notification create(
            User recipient,
            User actor,
            Story story,
            NotificationType type,
            String commentContent,
            String actorName
    ) {
        Notification notification = new Notification();

        notification.recipient = recipient;
        notification.actor = actor;
        notification.story = story;
        notification.type = type;

        String nickname = actorName;

        switch (type) {
            case LIKE -> {
                notification.title = "새로운 좋아요";
                notification.body = nickname
                        + "님이 내 게시글에 좋아요를 눌렀어요.";
            }

            case COMMENT -> {
                notification.title = nickname
                        + "님이 내 게시글에 댓글을 남겼어요";
                notification.body = commentContent;
            }

            case FOLLOW -> {
                notification.title = nickname
                        + "님이 날 팔로잉했어요";
                notification.body = null;
            }
        }

        return notification;
    }
}
