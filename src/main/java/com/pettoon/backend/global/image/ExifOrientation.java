package com.pettoon.backend.global.image;

/**
 * JPEG의 EXIF 방향(Orientation) 값을 읽는다.
 *
 * <p>카메라 사진은 픽셀을 돌리지 않고 "이 방향으로 보여 달라"는 값만 EXIF에 적어 두는 경우가 많다. 이미지 뷰어(앱의
 * Coil 등)는 이 값을 반영해 그리지만, Java ImageIO로 줄여 다시 저장한 축소본에는 값이 사라져 옆으로 누워 보인다.
 * 서버는 방향을 반영해 돌리지 않고, 방향 값이 있는 사진은 축소본을 만들지 않는 쪽을 택한다. (그 사진은 목록에도 원본이 나간다)
 * 값은 1~8이고 1이 회전 없음이다.
 *
 * <p>JPEG가 아니거나 EXIF가 없거나 깨져 있으면 1을 돌려준다. 어떤 경우에도 예외를 던지지 않는다.
 */
final class ExifOrientation {

    /** 회전 없음 */
    static final int NORMAL = 1;

    private static final int TAG_ORIENTATION = 0x0112;
    private static final int TYPE_SHORT = 3;

    private ExifOrientation() {
    }

    static int of(byte[] jpeg) {
        if (jpeg == null || jpeg.length < 4 || (jpeg[0] & 0xFF) != 0xFF || (jpeg[1] & 0xFF) != 0xD8) {
            return NORMAL;
        }
        try {
            return find(jpeg);
        } catch (RuntimeException e) {
            return NORMAL;   // 잘리거나 깨진 구조: 범위를 벗어난 읽기 등
        }
    }

    /** SOI 다음의 구간(마커)을 차례로 보며 EXIF(APP1)를 찾는다. 이미지 데이터(SOS)가 시작되면 끝낸다. */
    private static int find(byte[] data) {
        int pos = 2;
        while (pos + 4 <= data.length) {
            if ((data[pos] & 0xFF) != 0xFF) {
                return NORMAL;
            }
            int marker = data[pos + 1] & 0xFF;
            if (marker == 0xFF) {
                pos++;   // 마커 앞의 채움 바이트
                continue;
            }
            if (marker == 0xD9 || marker == 0xDA) {
                return NORMAL;   // 이미지 끝 또는 이미지 데이터 시작: 헤더 구간이 끝났다
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD8)) {
                pos += 2;   // 길이가 없는 마커
                continue;
            }
            int length = u16(data, pos + 2, false);
            if (length < 2) {
                return NORMAL;
            }
            if (marker == 0xE1 && isExifHeader(data, pos + 4)) {
                return readOrientation(data, pos + 10, Math.min(data.length, pos + 2 + length));
            }
            pos += 2 + length;
        }
        return NORMAL;
    }

    private static boolean isExifHeader(byte[] data, int offset) {
        return offset + 6 <= data.length
                && data[offset] == 'E' && data[offset + 1] == 'x' && data[offset + 2] == 'i' && data[offset + 3] == 'f'
                && data[offset + 4] == 0 && data[offset + 5] == 0;
    }

    /** tiff는 TIFF 헤더가 시작하는 위치, limit은 이 구간의 끝이다. 첫 번째 IFD에서 방향 태그를 찾는다. */
    private static int readOrientation(byte[] data, int tiff, int limit) {
        boolean little;
        if (data[tiff] == 'I' && data[tiff + 1] == 'I') {
            little = true;
        } else if (data[tiff] == 'M' && data[tiff + 1] == 'M') {
            little = false;
        } else {
            return NORMAL;
        }
        if (u16(data, tiff + 2, little) != 42) {
            return NORMAL;
        }
        int ifd = tiff + u32(data, tiff + 4, little);
        int entries = u16(data, ifd, little);
        for (int i = 0; i < entries; i++) {
            int entry = ifd + 2 + i * 12;
            if (entry + 12 > limit) {
                return NORMAL;
            }
            if (u16(data, entry, little) == TAG_ORIENTATION) {
                if (u16(data, entry + 2, little) != TYPE_SHORT) {
                    return NORMAL;
                }
                int value = u16(data, entry + 8, little);
                return value >= 1 && value <= 8 ? value : NORMAL;
            }
        }
        return NORMAL;
    }

    private static int u16(byte[] data, int offset, boolean little) {
        int first = data[offset] & 0xFF;
        int second = data[offset + 1] & 0xFF;
        return little ? second << 8 | first : first << 8 | second;
    }

    private static int u32(byte[] data, int offset, boolean little) {
        int value = little
                ? u16(data, offset + 2, true) << 16 | u16(data, offset, true)
                : u16(data, offset, false) << 16 | u16(data, offset + 2, false);
        if (value < 0 || value > data.length) {
            throw new IllegalArgumentException("범위를 벗어난 오프셋");
        }
        return value;
    }
}
