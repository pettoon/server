package com.pettoon.backend.global.storage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ThumbnailKeysTest {

    @Test
    void 확장자를_떼고_thumb_jpg를_붙인_같은_폴더의_키를_만든다() {
        assertThat(ThumbnailKeys.of("dev/webtoon-result/2/41/merged.png"))
                .isEqualTo("dev/webtoon-result/2/41/merged-thumb.jpg");
        assertThat(ThumbnailKeys.of("pets/0a1b2c3d.jpg")).isEqualTo("pets/0a1b2c3d-thumb.jpg");
        assertThat(ThumbnailKeys.of("pets/0a1b2c3d.webp")).isEqualTo("pets/0a1b2c3d-thumb.jpg");
    }

    @Test
    void 확장자가_없으면_그대로_붙인다() {
        assertThat(ThumbnailKeys.of("dev/x/file")).isEqualTo("dev/x/file-thumb.jpg");
    }

    @Test
    void 폴더_이름의_점은_확장자로_보지_않는다() {
        assertThat(ThumbnailKeys.of("dev/v1.2/file")).isEqualTo("dev/v1.2/file-thumb.jpg");
    }

    @Test
    void 비었거나_이미_축소본이면_만들지_않는다() {
        assertThat(ThumbnailKeys.of(null)).isNull();
        assertThat(ThumbnailKeys.of("")).isNull();
        assertThat(ThumbnailKeys.of("   ")).isNull();
        assertThat(ThumbnailKeys.of("dev/webtoon-result/2/41/merged-thumb.jpg")).isNull();
    }

    @Test
    void 화면에_보여줄_키는_축소본이_있으면_축소본_없으면_원본이다() {
        assertThat(ThumbnailKeys.display("dev/a.png", "dev/a-thumb.jpg")).isEqualTo("dev/a-thumb.jpg");
        assertThat(ThumbnailKeys.display("dev/a.png", null)).isEqualTo("dev/a.png");
        assertThat(ThumbnailKeys.display("dev/a.png", "  ")).isEqualTo("dev/a.png");
        assertThat(ThumbnailKeys.display(null, null)).isNull();
    }
}
