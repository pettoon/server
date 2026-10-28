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
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageProcessorTest {

    private static final Color PANEL = new Color(60, 120, 200);

    private final ImageProcessor processor = new ImageProcessor();

    @Test
    void 이미_2대1인_사진은_자르지_않고_크기만_맞춘다() throws IOException {
        // 앱이 2:1로 자른 사진: 왼쪽 절반 빨강, 오른쪽 절반 파랑. 양끝 색이 그대로 남아야 한다
        BufferedImage photo = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
        fill(photo, 0, 0, 200, 200, Color.RED);
        fill(photo, 200, 0, 200, 200, Color.BLUE);

        BufferedImage panel = processor.toPanel(encode(photo, "png"), 64, 32);

        assertThat(panel.getWidth()).isEqualTo(64);
        assertThat(panel.getHeight()).isEqualTo(32);
        assertThat(panel.getRGB(1, 16) & 0xFFFFFF).isEqualTo(Color.RED.getRGB() & 0xFFFFFF);
        assertThat(panel.getRGB(62, 16) & 0xFFFFFF).isEqualTo(Color.BLUE.getRGB() & 0xFFFFFF);
    }

    @Test
    void 더_가로로_긴_사진은_가운데_2대1만_남긴다() throws IOException {
        // 4:1 사진: 왼쪽 빨강 100, 가운데 초록 200, 오른쪽 파랑 100. 가운데 200×100(초록)만 남아야 한다
        BufferedImage wide = new BufferedImage(400, 100, BufferedImage.TYPE_INT_RGB);
        fill(wide, 0, 0, 100, 100, Color.RED);
        fill(wide, 100, 0, 200, 100, Color.GREEN);
        fill(wide, 300, 0, 100, 100, Color.BLUE);

        BufferedImage panel = processor.toPanel(encode(wide, "png"), 64, 32);

        assertThat(panel.getRGB(1, 1) & 0xFFFFFF).isEqualTo(Color.GREEN.getRGB() & 0xFFFFFF);
        assertThat(panel.getRGB(62, 30) & 0xFFFFFF).isEqualTo(Color.GREEN.getRGB() & 0xFFFFFF);
    }

    @Test
    void 세로로_긴_사진은_가운데_띠만_남긴다() throws IOException {
        // 100×300 사진: 위 빨강 125, 가운데 초록 50, 아래 파랑 125. 2:1이면 가운데 100×50(초록)만 남는다
        BufferedImage tall = new BufferedImage(100, 300, BufferedImage.TYPE_INT_RGB);
        fill(tall, 0, 0, 100, 125, Color.RED);
        fill(tall, 0, 125, 100, 50, Color.GREEN);
        fill(tall, 0, 175, 100, 125, Color.BLUE);

        BufferedImage panel = processor.toPanel(encode(tall, "png"), 40, 20);

        assertThat(panel.getRGB(20, 1) & 0xFFFFFF).isEqualTo(Color.GREEN.getRGB() & 0xFFFFFF);
        assertThat(panel.getRGB(20, 18) & 0xFFFFFF).isEqualTo(Color.GREEN.getRGB() & 0xFFFFFF);
    }

    @Test
    void 줄이기만_할_때도_비율에_맞춰_자른다() {
        BufferedImage square = solid(100, 100, Color.GREEN);
        fill(square, 0, 0, 100, 20, Color.RED);    // 2:1로 자르면 위 25행이 잘려 나간다

        BufferedImage fitted = processor.fit(square, 50, 25);

        assertThat(fitted.getWidth()).isEqualTo(50);
        assertThat(fitted.getHeight()).isEqualTo(25);
        assertThat(fitted.getRGB(25, 0) & 0xFFFFFF).isEqualTo(Color.GREEN.getRGB() & 0xFFFFFF);
    }

    @Test
    void 투명한_부분은_흰색이_된다() throws IOException {
        BufferedImage transparent = new BufferedImage(40, 20, BufferedImage.TYPE_INT_ARGB);

        BufferedImage panel = processor.toPanel(encode(transparent, "png"), 16, 8);

        assertThat(panel.getRGB(8, 4) & 0xFFFFFF).isEqualTo(0xFFFFFF);
    }

    @Test
    void 읽을_수_없는_파일은_INVALID_IMAGE이다() {
        assertThatThrownBy(() -> processor.toPanel(new byte[] {1, 2, 3, 4}, 64, 32))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_IMAGE));
        assertThatThrownBy(() -> processor.toPanel(new byte[0], 64, 32))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void 너무_큰_사진은_읽기_전에_거부한다() throws IOException {
        // 8000 x 8000 = 6400만 화소 (1비트 PNG라 파일은 작다)
        BufferedImage huge = new BufferedImage(8000, 8000, BufferedImage.TYPE_BYTE_BINARY);

        assertThatThrownBy(() -> processor.toPanel(encode(huge, "png"), 64, 32))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_IMAGE));
    }

    @Test
    void 세로로_합치면_폭은_그대로이고_높이는_각_높이의_합이다() throws IOException {
        BufferedImage red = solid(32, 16, new Color(220, 20, 20));
        BufferedImage green = solid(32, 16, new Color(20, 220, 20));
        BufferedImage blue = solid(32, 16, new Color(20, 20, 220));

        byte[] jpeg = processor.mergeVertical(List.of(red, green, blue));

        BufferedImage merged = ImageIO.read(new ByteArrayInputStream(jpeg));
        assertThat(merged.getWidth()).isEqualTo(32);
        assertThat(merged.getHeight()).isEqualTo(48);
        assertThat(new Color(merged.getRGB(16, 8)).getRed()).isGreaterThan(180);
        assertThat(new Color(merged.getRGB(16, 24)).getGreen()).isGreaterThan(180);
        assertThat(new Color(merged.getRGB(16, 40)).getBlue()).isGreaterThan(180);
    }

    @Test
    void 흰_띠_2개가_있으면_띠_사이를_컷으로_자른다() throws IOException {
        // 높이 300: 컷 0~94, 띠 95~104, 컷 105~194, 띠 195~204, 컷 205~299
        BufferedImage image = threePanels(120, 300, new int[][] {{95, 104}, {195, 204}});

        ImageProcessor.Panels panels = processor.splitPanels(encode(image, "png"));

        assertThat(panels.byBands()).isTrue();
        assertThat(heights(panels)).containsExactly(95, 90, 95);
        // 잘린 컷에는 흰 띠가 섞이지 않는다
        for (byte[] cut : panels.cuts()) {
            BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(cut));
            assertThat(decoded.getRGB(60, 0) & 0xFFFFFF).isEqualTo(PANEL.getRGB() & 0xFFFFFF);
            assertThat(decoded.getRGB(60, decoded.getHeight() - 1) & 0xFFFFFF).isEqualTo(PANEL.getRGB() & 0xFFFFFF);
        }
    }

    @Test
    void 띠가_없으면_높이를_3등분한다() throws IOException {
        BufferedImage image = threePanels(120, 300, new int[][] {});

        ImageProcessor.Panels panels = processor.splitPanels(encode(image, "png"));

        assertThat(panels.byBands()).isFalse();
        assertThat(heights(panels)).containsExactly(100, 100, 100);
    }

    @Test
    void 띠가_2개가_아니면_3등분한다() throws IOException {
        BufferedImage oneBand = threePanels(120, 300, new int[][] {{145, 154}});
        BufferedImage threeBands = threePanels(120, 300, new int[][] {{95, 104}, {145, 154}, {195, 204}});

        assertThat(processor.splitPanels(encode(oneBand, "png")).byBands()).isFalse();
        assertThat(processor.splitPanels(encode(threeBands, "png")).byBands()).isFalse();
    }

    @Test
    void 위아래_가장자리의_흰색은_띠로_보지_않는다() throws IOException {
        // 맨 위 0~9, 맨 아래 290~299가 흰색이고 중간 띠는 하나뿐
        BufferedImage image = threePanels(120, 300, new int[][] {{0, 9}, {145, 154}, {290, 299}});

        assertThat(processor.splitPanels(encode(image, "png")).byBands()).isFalse();
    }

    @Test
    void 컷이_너무_작게_나오면_3등분한다() throws IOException {
        // 띠 사이 간격이 5행뿐인 이상한 결과
        BufferedImage image = threePanels(120, 300, new int[][] {{100, 150}, {156, 200}});

        assertThat(processor.splitPanels(encode(image, "png")).byBands()).isFalse();
    }

    @Test
    void 띠로_자르면_원래_띠_두께를_돌려주고_3등분이면_기본_두께를_돌려준다() throws IOException {
        // 띠 높이가 각각 10, 14
        BufferedImage banded = threePanels(120, 300, new int[][] {{95, 104}, {195, 208}});
        BufferedImage noBands = threePanels(120, 300, new int[][] {});

        assertThat(processor.splitPanels(encode(banded, "png")).gap()).isEqualTo(12);   // (10 + 14) / 2
        assertThat(processor.splitPanels(encode(noBands, "png")).gap()).isEqualTo(ImageProcessor.DEFAULT_GAP);
    }

    @Test
    void 컷을_이어_붙이면_컷_높이의_합과_띠로_된_PNG_한_장이_된다() throws IOException {
        byte[] red = encode(solid(100, 40, Color.RED), "png");
        byte[] green = encode(solid(100, 60, Color.GREEN), "png");
        byte[] blue = encode(solid(100, 50, Color.BLUE), "png");

        BufferedImage stacked = ImageIO.read(new ByteArrayInputStream(processor.stack(List.of(red, green, blue), 8)));

        assertThat(stacked.getWidth()).isEqualTo(100);
        assertThat(stacked.getHeight()).isEqualTo(40 + 60 + 50 + 16);
        assertThat(stacked.getRGB(50, 20) & 0xFFFFFF).isEqualTo(Color.RED.getRGB() & 0xFFFFFF);
        assertThat(stacked.getRGB(50, 44) & 0xFFFFFF).as("띠").isEqualTo(0xFFFFFF);
        assertThat(stacked.getRGB(50, 78) & 0xFFFFFF).isEqualTo(Color.GREEN.getRGB() & 0xFFFFFF);
        assertThat(stacked.getRGB(50, 150) & 0xFFFFFF).isEqualTo(Color.BLUE.getRGB() & 0xFFFFFF);
    }

    @Test
    void 폭이_다른_컷은_첫_컷의_폭에_비율을_맞춘다() throws IOException {
        byte[] first = encode(solid(100, 40, Color.RED), "png");
        byte[] wider = encode(solid(200, 80, Color.GREEN), "png");   // 폭 100으로 줄이면 높이 40

        BufferedImage stacked = ImageIO.read(new ByteArrayInputStream(processor.stack(List.of(first, wider), 10)));

        assertThat(stacked.getWidth()).isEqualTo(100);
        assertThat(stacked.getHeight()).isEqualTo(40 + 40 + 10);
    }

    @Test
    void 읽을_수_없는_컷이면_예외이다() {
        assertThatThrownBy(() -> processor.stack(List.of(new byte[] {1, 2}), 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 읽을_수_없는_결과_이미지는_예외이다() {
        assertThatThrownBy(() -> processor.splitPanels(new byte[] {9, 9, 9}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static List<Integer> heights(ImageProcessor.Panels panels) throws IOException {
        return panels.cuts().stream().map(cut -> {
            try {
                return ImageIO.read(new ByteArrayInputStream(cut)).getHeight();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }).toList();
    }

    /** 전체를 컷 색으로 채우고, 주어진 행 구간[시작, 끝]만 흰색으로 칠한다. */
    private static BufferedImage threePanels(int width, int height, int[][] whiteRows) {
        BufferedImage image = solid(width, height, PANEL);
        for (int[] rows : whiteRows) {
            fill(image, 0, rows[0], width, rows[1] - rows[0] + 1, Color.WHITE);
        }
        return image;
    }

    private static BufferedImage solid(int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        fill(image, 0, 0, width, height, color);
        return image;
    }

    private static void fill(BufferedImage image, int x, int y, int width, int height, Color color) {
        Graphics2D g = image.createGraphics();
        g.setColor(color);
        g.fillRect(x, y, width, height);
        g.dispose();
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }
}
