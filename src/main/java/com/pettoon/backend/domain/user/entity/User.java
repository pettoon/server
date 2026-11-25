package com.pettoon.backend.domain.user.entity;

import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    /** 스토어 검수용 로그인(ReviewLoginService)이 쓰는 예약 값. 실제 카카오 ID는 양수라서 겹치지 않는다. */
    public static final long REVIEW_KAKAO_ID = -1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "kakao_id", nullable = false, unique = true)
    private Long kakaoId;

    @Column(name = "nickname", nullable = false, length = 50)
    private String nickname;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "profile_image_url", columnDefinition = "TEXT")
    private String profileImageUrl;

    @Column(name = "introduction", length = 100)
    private String introduction;

    @Column(name = "terms_agreed_at")
    private LocalDateTime termsAgreedAt;

    @Column(name = "privacy_agreed_at")
    private LocalDateTime privacyAgreedAt;

    @Column(name = "age_agreed_at")
    private LocalDateTime ageAgreedAt;

    @Column(name = "notification_enabled", nullable = false)
    private boolean notificationEnabled = false;

    @Column(name = "refresh_token_hash", length = 255)
    private String refreshTokenHash;

    @Column(name = "refresh_token_expires_at")
    private LocalDateTime refreshTokenExpiresAt;

    public void updateRefreshToken(
            String refreshTokenHash,
            LocalDateTime refreshTokenExpiresAt
    ) {
        this.refreshTokenHash = refreshTokenHash;
        this.refreshTokenExpiresAt = refreshTokenExpiresAt;
    }

    /** 스토어 검수용 계정인지. 검수 계정은 만화 생성 한도를 적용하지 않는다. */
    public boolean isReviewAccount() {
        return kakaoId != null && kakaoId == REVIEW_KAKAO_ID;
    }

    public void clearRefreshToken() {
        this.refreshTokenHash = null;
        this.refreshTokenExpiresAt = null;
    }

    public static User create(
            Long kakaoId,
            String nickname,
            String email
    ) {
        User user = new User();

        user.kakaoId = kakaoId;
        user.nickname = nickname;
        user.email = email;

        LocalDateTime now = LocalDateTime.now();

        user.ageAgreedAt = now;
        user.termsAgreedAt = now;
        user.privacyAgreedAt = now;

        return user;
    }

    public void updateIntroduction(String introduction) {
        this.introduction = introduction;
    }
}