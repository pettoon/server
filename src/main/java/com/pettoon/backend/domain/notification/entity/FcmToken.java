
package com.pettoon.backend.domain.notification.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "fcm_tokens",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_fcm_tokens_user_device",
                        columnNames = {"user_id", "device_id"}
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FcmToken extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "token", nullable = false, unique = true, columnDefinition = "TEXT")
    private String token;

    @Column(name = "device_id", nullable = false, length = 255)
    private String deviceId;

    public static FcmToken create(
            User user,
            String token,
            String deviceId
    ) {
        FcmToken fcmToken = new FcmToken();
        fcmToken.user = user;
        fcmToken.token = token;
        fcmToken.deviceId = deviceId;

        return fcmToken;
    }

    public void updateToken(String token) {
        this.token = token;
    }
}
