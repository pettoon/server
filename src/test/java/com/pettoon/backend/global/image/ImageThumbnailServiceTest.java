package com.pettoon.backend.global.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.support.InMemoryStorageService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageThumbnailServiceTest {

    private StorageService storage() {
        return new InMemoryStorageService();
    }

    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(40, 120, 200));
        g.fillRect(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static BufferedImage decode(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    @Test
    void 만화_축소본은_가로_720으로_같은_폴더에_저장한다() throws IOException {
        StorageService storage = storage();
        ImageThumbnailService service = new ImageThumbnailService(storage, new ImageProcessor());
        storage.put("dev/webtoon-result/2/41/merged.png", png(1440, 4320), "image/png");

        String thumbKey = service.createWebtoonThumbnail("dev/webtoon-result/2/41/merged.png");

        assertThat(thumbKey).isEqualTo("dev/webtoon-result/2/41/merged-thumb.jpg");
        BufferedImage thumb = decode(storage.get(thumbKey));
        assertThat(thumb.getWidth()).isEqualTo(720);
        assertThat(thumb.getHeight()).isEqualTo(2160);
    }

    @Test
    void 프로필_축소본은_원본_바이트로_만들고_긴_변_256_이하이다() throws IOException {
        StorageService storage = storage();
        ImageThumbnailService service = new ImageThumbnailService(storage, new ImageProcessor());

        String thumbKey = service.createProfileThumbnail("pets/abc.jpg", png(1080, 1080));

        assertThat(thumbKey).isEqualTo("pets/abc-thumb.jpg");
        BufferedImage thumb = decode(storage.get(thumbKey));
        assertThat(thumb.getWidth()).isEqualTo(256);
        assertThat(thumb.getHeight()).isEqualTo(256);
    }

    @Test
    void 읽을_수_없는_이미지면_null이고_아무것도_저장하지_않는다() {
        StorageService storage = mock(StorageService.class);
        ImageThumbnailService service = new ImageThumbnailService(storage, new ImageProcessor());

        assertThat(service.createProfileThumbnail("pets/abc.webp", new byte[] {1, 2, 3})).isNull();

        verify(storage, never()).put(anyString(), any(), anyString());
    }

    @Test
    void 방향_정보가_있는_JPEG는_회전을_반영하지_못하므로_축소본을_만들지_않는다() throws IOException {
        StorageService storage = mock(StorageService.class);
        ImageThumbnailService service = new ImageThumbnailService(storage, new ImageProcessor());
        byte[] rotated = ExifOrientationTest.withExifOrientation(ExifOrientationTest.plainJpeg(), 6, false);

        // 원본은 Coil 같은 뷰어가 방향을 반영해 그리지만, 축소본은 반영하지 못해 옆으로 누워 보일 수 있다
        assertThat(service.createProfileThumbnail("pets/rotated.jpg", rotated)).isNull();

        verify(storage, never()).put(anyString(), any(), anyString());
    }

    @Test
    void 방향이_정상인_JPEG는_축소본을_만든다() throws IOException {
        StorageService storage = storage();
        ImageThumbnailService service = new ImageThumbnailService(storage, new ImageProcessor());
        byte[] upright = ExifOrientationTest.withExifOrientation(ExifOrientationTest.plainJpeg(), 1, true);

        assertThat(service.createProfileThumbnail("pets/upright.jpg", upright)).isEqualTo("pets/upright-thumb.jpg");
    }

    @Test
    void 원본_파일이_없으면_null이다() {
        ImageThumbnailService service = new ImageThumbnailService(storage(), new ImageProcessor());

        assertThat(service.createWebtoonThumbnail("dev/webtoon-result/9/9/merged.png")).isNull();
    }

    @Test
    void 저장에_실패하면_null이다() throws IOException {
        StorageService storage = mock(StorageService.class);
        doThrow(new CustomException(CustomErrorCode.STORAGE_ERROR)).when(storage).put(anyString(), any(), anyString());
        ImageThumbnailService service = new ImageThumbnailService(storage, new ImageProcessor());

        assertThat(service.createProfileThumbnail("pets/abc.jpg", png(100, 100))).isNull();
    }

    @Test
    void 원본_키가_비었거나_이미_축소본이면_만들지_않는다() throws IOException {
        StorageService storage = mock(StorageService.class);
        ImageThumbnailService service = new ImageThumbnailService(storage, new ImageProcessor());

        assertThat(service.createWebtoonThumbnail(null)).isNull();
        assertThat(service.createWebtoonThumbnail("dev/a/merged-thumb.jpg")).isNull();
        assertThat(service.createProfileThumbnail("", png(10, 10))).isNull();

        verify(storage, never()).put(anyString(), any(), anyString());
    }
}
