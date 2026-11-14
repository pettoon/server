package com.pettoon.backend.global.image;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ExifOrientationTest {

    /** EXIF가 없는 평범한 JPEG */
    static byte[] plainJpeg() throws IOException {
        BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    /** SOI 바로 뒤에 EXIF(APP1) 구간을 끼워 넣는다. orientation만 담은 최소 TIFF 구조다. */
    static byte[] withExifOrientation(byte[] jpeg, int orientation, boolean littleEndian) {
        ByteArrayOutputStream tiff = new ByteArrayOutputStream();
        if (littleEndian) {
            tiff.writeBytes(new byte[] {'I', 'I', 0x2A, 0x00, 8, 0, 0, 0});
        } else {
            tiff.writeBytes(new byte[] {'M', 'M', 0x00, 0x2A, 0, 0, 0, 8});
        }
        writeShort(tiff, 1, littleEndian);                 // IFD0 항목 수
        writeShort(tiff, 0x0112, littleEndian);            // 태그: Orientation
        writeShort(tiff, 3, littleEndian);                 // 형식: SHORT
        writeInt(tiff, 1, littleEndian);                   // 개수
        writeShort(tiff, orientation, littleEndian);       // 값(4바이트 중 앞 2바이트)
        writeShort(tiff, 0, littleEndian);
        writeInt(tiff, 0, littleEndian);                   // 다음 IFD 없음

        ByteArrayOutputStream segment = new ByteArrayOutputStream();
        segment.writeBytes(new byte[] {'E', 'x', 'i', 'f', 0, 0});
        segment.writeBytes(tiff.toByteArray());

        ByteArrayOutputStream result = new ByteArrayOutputStream();
        result.write(jpeg[0]);
        result.write(jpeg[1]);                             // SOI
        result.write(0xFF);
        result.write(0xE1);                                // APP1
        int length = segment.size() + 2;
        result.write(length >> 8);
        result.write(length & 0xFF);
        result.writeBytes(segment.toByteArray());
        result.write(jpeg, 2, jpeg.length - 2);
        return result.toByteArray();
    }

    private static void writeShort(ByteArrayOutputStream out, int value, boolean little) {
        if (little) {
            out.write(value & 0xFF);
            out.write((value >> 8) & 0xFF);
        } else {
            out.write((value >> 8) & 0xFF);
            out.write(value & 0xFF);
        }
    }

    private static void writeInt(ByteArrayOutputStream out, int value, boolean little) {
        if (little) {
            writeShort(out, value & 0xFFFF, true);
            writeShort(out, (value >> 16) & 0xFFFF, true);
        } else {
            writeShort(out, (value >> 16) & 0xFFFF, false);
            writeShort(out, value & 0xFFFF, false);
        }
    }

    @Test
    void EXIF가_없는_JPEG는_회전_없음이다() throws IOException {
        assertThat(ExifOrientation.of(plainJpeg())).isEqualTo(ExifOrientation.NORMAL);
    }

    @Test
    void 빅엔디언_EXIF의_방향_값을_읽는다() throws IOException {
        assertThat(ExifOrientation.of(withExifOrientation(plainJpeg(), 6, false))).isEqualTo(6);
        assertThat(ExifOrientation.of(withExifOrientation(plainJpeg(), 8, false))).isEqualTo(8);
    }

    @Test
    void 리틀엔디언_EXIF의_방향_값을_읽는다() throws IOException {
        assertThat(ExifOrientation.of(withExifOrientation(plainJpeg(), 3, true))).isEqualTo(3);
        assertThat(ExifOrientation.of(withExifOrientation(plainJpeg(), 6, true))).isEqualTo(6);
    }

    @Test
    void 방향이_1이면_회전_없음이다() throws IOException {
        assertThat(ExifOrientation.of(withExifOrientation(plainJpeg(), 1, false))).isEqualTo(ExifOrientation.NORMAL);
    }

    @Test
    void 범위를_벗어난_방향_값은_회전_없음으로_본다() throws IOException {
        assertThat(ExifOrientation.of(withExifOrientation(plainJpeg(), 9, false))).isEqualTo(ExifOrientation.NORMAL);
        assertThat(ExifOrientation.of(withExifOrientation(plainJpeg(), 0, true))).isEqualTo(ExifOrientation.NORMAL);
    }

    @Test
    void JPEG가_아니면_회전_없음이다() throws IOException {
        BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);

        assertThat(ExifOrientation.of(png.toByteArray())).isEqualTo(ExifOrientation.NORMAL);
        assertThat(ExifOrientation.of(new byte[] {1, 2, 3})).isEqualTo(ExifOrientation.NORMAL);
        assertThat(ExifOrientation.of(new byte[0])).isEqualTo(ExifOrientation.NORMAL);
        assertThat(ExifOrientation.of(null)).isEqualTo(ExifOrientation.NORMAL);
    }

    @Test
    void 잘리거나_깨진_EXIF는_예외_없이_회전_없음으로_본다() throws IOException {
        byte[] full = withExifOrientation(plainJpeg(), 6, false);

        // EXIF 구간 안에서 잘라 보며 어느 지점에서도 예외가 나지 않아야 한다
        for (int length = 0; length < 40; length++) {
            byte[] truncated = Arrays.copyOf(full, length);
            assertThat(ExifOrientation.of(truncated)).isBetween(1, 8);
        }
    }

    @Test
    void 구간_길이가_잘못된_EXIF는_회전_없음으로_본다() throws IOException {
        byte[] broken = withExifOrientation(plainJpeg(), 6, false);
        broken[4] = 0;   // APP1 길이를 0으로 망가뜨린다
        broken[5] = 0;

        assertThat(ExifOrientation.of(broken)).isEqualTo(ExifOrientation.NORMAL);
    }

    @Test
    void 다른_APP1_구간_뒤에_있는_EXIF도_찾는다() throws IOException {
        // XMP 같은 다른 APP1이 먼저 나오는 경우
        byte[] jpeg = withExifOrientation(plainJpeg(), 6, false);
        byte[] other = {(byte) 0xFF, (byte) 0xE1, 0x00, 0x06, 'X', 'M', 'P', 0};
        byte[] result = new byte[jpeg.length + other.length];
        System.arraycopy(jpeg, 0, result, 0, 2);
        System.arraycopy(other, 0, result, 2, other.length);
        System.arraycopy(jpeg, 2, result, 2 + other.length, jpeg.length - 2);

        assertThat(ExifOrientation.of(result)).isEqualTo(6);
    }
}
