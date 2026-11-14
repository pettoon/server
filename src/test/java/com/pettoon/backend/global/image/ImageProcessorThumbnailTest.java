package com.pettoon.backend.global.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageProcessorThumbnailTest {

    private final ImageProcessor processor = new ImageProcessor();

    @Test
    void 가로가_넘으면_비율을_지켜_가로에_맞춘다() throws IOException {
        // 합성 만화처럼 세로로 긴 이미지: 2000×6000 → 가로 720이면 세로 2160
        byte[] png = encode(solid(2000, 6000, Color.BLUE, BufferedImage.TYPE_INT_RGB), "png");

        BufferedImage thumb = decode(processor.toThumbnail(png, 720, 4000));

        assertThat(thumb.getWidth()).isEqualTo(720);
        assertThat(thumb.getHeight()).isEqualTo(2160);
    }

    @Test
    void 세로_한도가_더_작으면_세로에_맞춘다() throws IOException {
        byte[] png = encode(solid(2000, 6000, Color.BLUE, BufferedImage.TYPE_INT_RGB), "png");

        BufferedImage thumb = decode(processor.toThumbnail(png, 256, 256));

        assertThat(thumb.getHeight()).isEqualTo(256);
        assertThat(thumb.getWidth()).isEqualTo(85);   // 2000 × 256 / 6000 = 85.3
    }

    @Test
    void 한도보다_작은_이미지는_키우지_않는다() throws IOException {
        byte[] png = encode(solid(300, 200, Color.GREEN, BufferedImage.TYPE_INT_RGB), "png");

        BufferedImage thumb = decode(processor.toThumbnail(png, 720, 4000));

        assertThat(thumb.getWidth()).isEqualTo(300);
        assertThat(thumb.getHeight()).isEqualTo(200);
    }

    @Test
    void 결과는_JPEG이고_원본보다_훨씬_작다() throws IOException {
        // 사진처럼 부드러운 바탕에 잡음이 섞인 이미지. 잡음 때문에 PNG는 커지고, 줄이면 잡음이 평균되어 JPEG는 작아진다
        java.util.Random random = new java.util.Random(7);
        BufferedImage photo = new BufferedImage(1500, 3000, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < photo.getHeight(); y++) {
            for (int x = 0; x < photo.getWidth(); x++) {
                int r = clamp(x * 255 / 1500 + random.nextInt(17) - 8);
                int g = clamp(y * 255 / 3000 + random.nextInt(17) - 8);
                int b = clamp(128 + random.nextInt(17) - 8);
                photo.setRGB(x, y, r << 16 | g << 8 | b);
            }
        }
        byte[] png = encode(photo, "png");

        byte[] thumb = processor.toThumbnail(png, 720, 4000);

        assertThat(thumb[0] & 0xFF).isEqualTo(0xFF);   // JPEG 시작 표시
        assertThat(thumb[1] & 0xFF).isEqualTo(0xD8);
        assertThat(thumb.length).isLessThan(png.length / 4);
    }

    @Test
    void 투명한_부분은_흰색으로_채운다() throws IOException {
        BufferedImage transparent = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);   // 전부 투명

        BufferedImage thumb = decode(processor.toThumbnail(encode(transparent, "png"), 50, 50));

        int rgb = thumb.getRGB(10, 10);
        assertThat((rgb >> 16) & 0xFF).isGreaterThan(240);
        assertThat((rgb >> 8) & 0xFF).isGreaterThan(240);
        assertThat(rgb & 0xFF).isGreaterThan(240);
    }

    @Test
    void 읽을_수_없는_파일은_INVALID_IMAGE이다() {
        assertThatThrownBy(() -> processor.toThumbnail(new byte[] {1, 2, 3}, 720, 4000))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_IMAGE));
    }

    @Test
    void 한도가_1보다_작으면_예외이다() throws IOException {
        byte[] png = encode(solid(10, 10, Color.RED, BufferedImage.TYPE_INT_RGB), "png");

        assertThatThrownBy(() -> processor.toThumbnail(png, 0, 100)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> processor.toThumbnail(png, 100, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static BufferedImage decode(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    private static BufferedImage solid(int width, int height, Color color, int type) {
        BufferedImage image = new BufferedImage(width, height, type);
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }
}
