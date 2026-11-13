package com.pettoon.backend.global.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pettoon.backend.global.exception.CustomException;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalStorageService service() {
        return new LocalStorageService(new StorageProperties("local", tempDir.toString(), "b", "r", 60, 30));
    }

    @Test
    void 저장_읽기_삭제() {
        LocalStorageService service = service();
        String key = "dev/webtoon-result/1/2/cut-1.png";

        assertThat(service.exists(key)).isFalse();
        service.put(key, new byte[] {1, 2, 3}, "image/png");
        assertThat(service.exists(key)).isTrue();

        assertThat(service.get(key)).containsExactly(1, 2, 3);
        assertThat(service.presignGet(key)).startsWith("file:");

        service.delete(key);
        assertThatThrownBy(() -> service.get(key)).isInstanceOf(CustomException.class);
    }

    @Test
    void 상위_경로_접근은_거부() {
        assertThatThrownBy(() -> service().put("../escape.png", new byte[] {1}, "image/png"))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void 업로드_주소는_저장될_파일_위치이고_상위_경로는_거부() {
        LocalStorageService service = service();

        assertThat(service.presignPut("dev/pet-profile/1/a.jpg", "image/jpeg", 10, Duration.ofMinutes(5)))
                .startsWith("file:")
                .endsWith("/dev/pet-profile/1/a.jpg");
        assertThatThrownBy(() -> service.presignPut("../a.jpg", "image/jpeg", 10, Duration.ofMinutes(5)))
                .isInstanceOf(CustomException.class);
    }
}
