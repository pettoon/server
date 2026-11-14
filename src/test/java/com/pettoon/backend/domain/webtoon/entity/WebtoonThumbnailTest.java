package com.pettoon.backend.domain.webtoon.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class WebtoonThumbnailTest {

    private static Webtoon webtoon() {
        return Webtoon.create(null, null, "dev/webtoon-result/2/41/merged.png", "내용", List.of(), LocalDate.of(2026, 11, 5));
    }

    @Test
    void 새로_만든_만화는_축소본이_없다() {
        assertThat(webtoon().getThumbnailKey()).isNull();
    }

    @Test
    void 축소본_키를_저장한다() {
        Webtoon webtoon = webtoon();

        webtoon.updateThumbnail("dev/webtoon-result/2/41/merged-thumb.jpg");

        assertThat(webtoon.getThumbnailKey()).isEqualTo("dev/webtoon-result/2/41/merged-thumb.jpg");
    }

    @Test
    void 이미지를_바꾸면_이전_축소본_키는_지워진다() {
        Webtoon webtoon = webtoon();
        webtoon.updateThumbnail("dev/webtoon-result/2/41/merged-thumb.jpg");

        webtoon.changeImage("dev/webtoon-result/2/55/merged.png");

        assertThat(webtoon.getImageUrl()).isEqualTo("dev/webtoon-result/2/55/merged.png");
        assertThat(webtoon.getThumbnailKey()).isNull();
    }
}
