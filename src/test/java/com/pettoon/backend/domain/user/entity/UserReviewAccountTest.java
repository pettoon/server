package com.pettoon.backend.domain.user.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserReviewAccountTest {

    @Test
    void 검수용_예약_카카오_ID를_가진_사용자만_검수_계정이다() {
        assertThat(User.create(User.REVIEW_KAKAO_ID, "Review User", null).isReviewAccount()).isTrue();
        assertThat(User.create(123456L, "일반", null).isReviewAccount()).isFalse();
    }
}
