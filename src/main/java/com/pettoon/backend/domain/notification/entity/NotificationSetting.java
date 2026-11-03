
package com.pettoon.backend.domain.notification.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "notification_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationSetting extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true
    )
    private User user;

    @Column(name = "like_enabled", nullable = false)
    private boolean likeEnabled = true;

    @Column(name = "comment_enabled", nullable = false)
    private boolean commentEnabled = true;

    @Column(name = "follow_enabled", nullable = false)
    private boolean followEnabled = true;

    public static NotificationSetting create(User user) {
        NotificationSetting setting = new NotificationSetting();
        setting.user = user;
        return setting;
    }

    public void update(
            Boolean likeEnabled,
            Boolean commentEnabled,
            Boolean followEnabled
    ) {
        if (likeEnabled != null) {
            this.likeEnabled = likeEnabled;
        }

        if (commentEnabled != null) {
            this.commentEnabled = commentEnabled;
        }

        if (followEnabled != null) {
            this.followEnabled = followEnabled;
        }
    }
}
