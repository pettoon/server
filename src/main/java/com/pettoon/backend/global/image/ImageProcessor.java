package com.pettoon.backend.global.image;

import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 만화 생성에 쓰는 이미지 처리: 사진을 정한 비율로 맞추기, 세로로 합치기, AI 결과를 3컷으로 자르기.
 * 큰 사진을 한꺼번에 메모리에 올리지 않도록 읽을 때 축소한다. (개발서버 메모리 2GiB)
 */
@Slf4j
@Component
public class ImageProcessor {

    /** 이보다 큰 사진은 거부한다. (가로×세로) */
    static final long MAX_PIXELS = 50_000_000L;

    private static final float JPEG_QUALITY = 0.88f;

    /** 컷 사이 흰 띠로 보는 조건: 한 줄의 색 평균이 이 값보다 밝고 */
    private static final double BAND_MIN_MEAN = 240;

    /** 색 편차가 이 값보다 작음 */
    private static final double BAND_MAX_STDDEV = 12;

    /** 위·아래 가장자리 10%는 띠를 찾지 않는다. */
    private static final double BAND_EDGE_MARGIN = 0.10;

    /** 자른 컷이 전체 높이의 이 비율보다 작으면 잘못 찾은 것으로 본다. */
    private static final double MIN_PANEL_RATIO = 0.10;

    /** 컷 3장 (PNG) 과 자른 방식 */
    public record Panels(List<byte[]> cuts, boolean byBands, int gap) {
    }

    /** 띠를 찾지 못했을 때 컷 사이에 두는 흰 띠 높이 */
    static final int DEFAULT_GAP = 12;

    /**
     * 사진을 읽어 width:height 비율로 가운데를 자르고 width×height로 맞춘다. 앱이 이미 같은 비율로 자른 사진이면
     * 잘리는 곳 없이 크기만 바뀐다. 읽을 수 없는 파일은 INVALID_IMAGE.
     */
    public BufferedImage toPanel(byte[] source, int width, int height) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new CustomException(CustomErrorCode.INVALID_IMAGE);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                int sourceWidth = reader.getWidth(0);
                int sourceHeight = reader.getHeight(0);
                if (sourceWidth <= 0 || sourceHeight <= 0 || (long) sourceWidth * sourceHeight > MAX_PIXELS) {
                    throw new CustomException(CustomErrorCode.INVALID_IMAGE);
                }
                ImageReadParam param = reader.getDefaultReadParam();
                // 줄여 읽은 뒤에도 가로·세로 모두 목표의 2배 이상이 남도록 건너뛸 픽셀 수를 정한다
                int step = Math.max(1, Math.min(sourceWidth / (width * 2), sourceHeight / (height * 2)));
                param.setSourceSubsampling(step, step, 0, 0);
                return fit(reader.read(0, param), width, height);
            } finally {
                reader.dispose();
            }
        } catch (CustomException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            log.warn("사진을 읽지 못했습니다: {}", e.toString());
            throw new CustomException(CustomErrorCode.INVALID_IMAGE);
        }
    }

    /**
     * 화면 목록에 쓸 축소본(JPEG)을 만든다. 비율은 그대로 두고 maxWidth×maxHeight 안에 들어오게 줄이며, 이미 작은
     * 이미지는 키우지 않는다. 투명한 부분은 흰색으로 채운다. 읽을 수 없는 파일은 INVALID_IMAGE.
     * 큰 이미지를 통째로 메모리에 올리지 않도록 읽을 때 줄여서 읽는다.
     */
    public byte[] toThumbnail(byte[] source, int maxWidth, int maxHeight) {
        if (maxWidth < 1 || maxHeight < 1) {
            throw new IllegalArgumentException("축소본 크기는 1 이상이어야 합니다: " + maxWidth + "x" + maxHeight);
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            Iterator<ImageReader> readers = input == null ? null : ImageIO.getImageReaders(input);
            if (readers == null || !readers.hasNext()) {
                throw new CustomException(CustomErrorCode.INVALID_IMAGE);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                int sourceWidth = reader.getWidth(0);
                int sourceHeight = reader.getHeight(0);
                if (sourceWidth <= 0 || sourceHeight <= 0 || (long) sourceWidth * sourceHeight > MAX_PIXELS) {
                    throw new CustomException(CustomErrorCode.INVALID_IMAGE);
                }
                double scale = Math.min(1.0, Math.min((double) maxWidth / sourceWidth, (double) maxHeight / sourceHeight));
                int width = Math.max(1, (int) Math.round(sourceWidth * scale));
                int height = Math.max(1, (int) Math.round(sourceHeight * scale));

                ImageReadParam param = reader.getDefaultReadParam();
                // 줄여 읽은 뒤에도 목표의 2배 이상이 남도록 건너뛸 픽셀 수를 정한다
                int step = Math.max(1, Math.min(sourceWidth / (width * 2), sourceHeight / (height * 2)));
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage decoded = reader.read(0, param);

                BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = resized.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    g.setColor(Color.WHITE);
                    g.fillRect(0, 0, width, height);
                    g.drawImage(decoded, 0, 0, width, height, null);
                } finally {
                    g.dispose();
                }
                return toJpeg(resized);
            } finally {
                reader.dispose();
            }
        } catch (CustomException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            log.warn("축소본을 만들 이미지를 읽지 못했습니다: {}", e.toString());
            throw new CustomException(CustomErrorCode.INVALID_IMAGE);
        }
    }

    /** width:height 비율로 가운데를 잘라 width×height로 줄이거나 늘린다. 투명한 부분은 흰색으로 채운다. */
    public BufferedImage fit(BufferedImage source, int width, int height) {
        // 폭을 다 쓰고 위아래를 자르는 것이 기본이고, 목표보다 가로로 긴 사진이면 높이를 다 쓰고 양옆을 자른다
        int cropWidth = source.getWidth();
        int cropHeight = Math.max(1, (int) Math.round((double) cropWidth * height / width));
        if (cropHeight > source.getHeight()) {
            cropHeight = source.getHeight();
            cropWidth = Math.max(1, (int) Math.round((double) cropHeight * width / height));
        }
        int x = (source.getWidth() - cropWidth) / 2;
        int y = (source.getHeight() - cropHeight) / 2;

        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.drawImage(source, 0, 0, width, height, x, y, x + cropWidth, y + cropHeight, null);
        } finally {
            g.dispose();
        }
        return result;
    }

    /** 폭이 같은 이미지들을 위에서 아래로 붙여 JPEG로 만든다. */
    public byte[] mergeVertical(List<BufferedImage> images) {
        int width = images.get(0).getWidth();
        int height = images.stream().mapToInt(BufferedImage::getHeight).sum();
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            int y = 0;
            for (BufferedImage image : images) {
                g.drawImage(image, 0, y, null);
                y += image.getHeight();
            }
        } finally {
            g.dispose();
        }
        return toJpeg(canvas);
    }

    /**
     * AI가 만든 세로 3컷 이미지를 컷 3장으로 자른다. 컷 사이 흰 가로 띠 2개를 찾으면 그 사이를 자르고,
     * 아니면 높이를 3등분한다. (표본이 적어 항상 띠가 2개라고 확정할 수 없다)
     */
    public Panels splitPanels(byte[] png) {
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(png));
        } catch (IOException e) {
            throw new IllegalArgumentException("결과 이미지를 읽을 수 없습니다.", e);
        }
        if (image == null) {
            throw new IllegalArgumentException("결과 이미지를 읽을 수 없습니다.");
        }

        int height = image.getHeight();
        List<int[]> bands = findBands(image);
        int[][] ranges = null;
        if (bands.size() == 2) {
            ranges = new int[][] {
                    {0, bands.get(0)[0]},
                    {bands.get(0)[1] + 1, bands.get(1)[0]},
                    {bands.get(1)[1] + 1, height}};
            for (int[] range : ranges) {
                if (range[1] - range[0] < height * MIN_PANEL_RATIO) {
                    ranges = null;
                    break;
                }
            }
        }
        boolean byBands = ranges != null;
        if (!byBands) {
            int third = height / 3;
            ranges = new int[][] {{0, third}, {third, third * 2}, {third * 2, height}};
        }

        List<byte[]> cuts = new ArrayList<>();
        for (int[] range : ranges) {
            cuts.add(toPng(image.getSubimage(0, range[0], image.getWidth(), range[1] - range[0])));
        }
        log.info("결과 이미지를 {} 방식으로 3컷으로 잘랐습니다. height={} bands={}",
                byBands ? "띠 기준" : "3등분", height, bands.size());
        // 컷을 다시 이어 붙일 때(E-1) 원래 띠 두께를 지키도록 두 띠의 평균 두께를 함께 돌려준다.
        int gap = byBands
                ? ((bands.get(0)[1] - bands.get(0)[0] + 1) + (bands.get(1)[1] - bands.get(1)[0] + 1)) / 2
                : DEFAULT_GAP;
        return new Panels(cuts, byBands, gap);
    }

    /** 흰 띠 구간 목록 [시작 행, 끝 행]. 위·아래 가장자리는 제외한다. */
    private List<int[]> findBands(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int[] row = new int[width];
        List<int[]> runs = new ArrayList<>();
        int start = -1;
        for (int y = 0; y < height; y++) {
            image.getRGB(0, y, width, 1, row, 0, width);
            if (isWhiteRow(row)) {
                if (start < 0) {
                    start = y;
                }
            } else if (start >= 0) {
                runs.add(new int[] {start, y - 1});
                start = -1;
            }
        }
        if (start >= 0) {
            runs.add(new int[] {start, height - 1});
        }
        return runs.stream()
                .filter(run -> run[0] > height * BAND_EDGE_MARGIN && run[1] < height * (1 - BAND_EDGE_MARGIN))
                .toList();
    }

    private boolean isWhiteRow(int[] row) {
        double[] sum = new double[3];
        double[] sumSquares = new double[3];
        for (int pixel : row) {
            for (int channel = 0; channel < 3; channel++) {
                int value = (pixel >> (16 - 8 * channel)) & 0xFF;
                sum[channel] += value;
                sumSquares[channel] += (double) value * value;
            }
        }
        double minMean = Double.MAX_VALUE;
        double maxStddev = 0;
        for (int channel = 0; channel < 3; channel++) {
            double mean = sum[channel] / row.length;
            double variance = Math.max(0, sumSquares[channel] / row.length - mean * mean);
            minMean = Math.min(minMean, mean);
            maxStddev = Math.max(maxStddev, Math.sqrt(variance));
        }
        return minMean > BAND_MIN_MEAN && maxStddev < BAND_MAX_STDDEV;
    }

    /**
     * 컷 이미지(PNG)들을 위에서 아래로 gap만큼 흰 띠를 두고 이어 붙여 PNG 한 장으로 만든다.
     * 폭이 다른 컷은 첫 컷의 폭에 비율을 맞춰 줄이거나 늘린다.
     */
    public byte[] stack(List<byte[]> cuts, int gap) {
        List<BufferedImage> images = new ArrayList<>();
        for (byte[] cut : cuts) {
            try {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(cut));
                if (image == null) {
                    throw new IllegalArgumentException("컷 이미지를 읽을 수 없습니다.");
                }
                images.add(image);
            } catch (IOException e) {
                throw new IllegalArgumentException("컷 이미지를 읽을 수 없습니다.", e);
            }
        }
        int width = images.get(0).getWidth();
        List<BufferedImage> fitted = new ArrayList<>();
        int height = gap * (images.size() - 1);
        for (BufferedImage image : images) {
            if (image.getWidth() != width) {
                int scaledHeight = Math.max(1, Math.round((float) image.getHeight() * width / image.getWidth()));
                BufferedImage scaled = new BufferedImage(width, scaledHeight, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = scaled.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(image, 0, 0, width, scaledHeight, null);
                } finally {
                    g.dispose();
                }
                image = scaled;
            }
            fitted.add(image);
            height += image.getHeight();
        }

        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            int y = 0;
            for (BufferedImage image : fitted) {
                g.drawImage(image, 0, y, null);
                y += image.getHeight() + gap;
            }
        } finally {
            g.dispose();
        }
        return toPng(canvas);
    }

    public byte[] toJpeg(BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), param);
            stream.flush();
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("JPEG 변환에 실패했습니다.", e);
        } finally {
            writer.dispose();
        }
    }

    private byte[] toPng(BufferedImage image) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("PNG 변환에 실패했습니다.", e);
        }
    }
}
