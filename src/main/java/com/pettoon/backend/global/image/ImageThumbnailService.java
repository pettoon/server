package com.pettoon.backend.global.image;

import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.ThumbnailKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 목록 화면용 축소본을 만들어 원본 옆에 저장한다.
 *
 * <p>축소본은 덤이라서 만들지 못해도(읽을 수 없는 형식, 저장 오류 등) 예외를 던지지 않고 null을 돌려준다.
 * 호출한 쪽은 null이면 축소본 키를 비워 두고, 화면에는 원본이 나간다. 저장·수정 같은 본 작업이 축소본 때문에
 * 실패하면 안 되기 때문이다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageThumbnailService {

    /** 합성 만화 목록용. 가로 기준이고 세로는 비율대로 따라온다. */
    static final int WEBTOON_MAX_WIDTH = 720;
    static final int WEBTOON_MAX_HEIGHT = 4000;

    /** 프로필 사진 목록용. 아바타는 최대 84dp(3배율 약 250px)로 그린다. */
    static final int PROFILE_MAX_SIDE = 256;

    private final StorageService storageService;
    private final ImageProcessor imageProcessor;

    /** 저장소의 만화 합성 이미지를 읽어 축소본을 만들고 그 키를 돌려준다. 만들지 못하면 null. */
    public String createWebtoonThumbnail(String sourceKey) {
        String thumbnailKey = ThumbnailKeys.of(sourceKey);
        if (thumbnailKey == null) {
            return null;
        }
        try {
            byte[] source = storageService.get(sourceKey);
            return store(thumbnailKey, source, WEBTOON_MAX_WIDTH, WEBTOON_MAX_HEIGHT);
        } catch (RuntimeException e) {
            log.warn("만화 축소본 생성 실패 key={} : {}", sourceKey, e.toString());
            return null;
        }
    }

    /** 이미 가지고 있는 프로필 사진 바이트로 축소본을 만들고 그 키를 돌려준다. 만들지 못하면 null. */
    public String createProfileThumbnail(String sourceKey, byte[] source) {
        String thumbnailKey = ThumbnailKeys.of(sourceKey);
        if (thumbnailKey == null) {
            return null;
        }
        try {
            return store(thumbnailKey, source, PROFILE_MAX_SIDE, PROFILE_MAX_SIDE);
        } catch (RuntimeException e) {
            log.warn("프로필 축소본 생성 실패 key={} : {}", sourceKey, e.toString());
            return null;
        }
    }

    /** 축소본을 만들어 저장하고 키를 돌려준다. 방향(EXIF) 정보가 있는 사진은 만들지 않고 null을 돌려준다. */
    private String store(String thumbnailKey, byte[] source, int maxWidth, int maxHeight) {
        if (ExifOrientation.of(source) != ExifOrientation.NORMAL) {
            // 서버는 방향을 반영해 돌리지 않는다. 원본은 뷰어가 방향대로 그리므로 이 사진은 목록에도 원본을 쓴다.
            log.info("EXIF 방향 정보가 있어 축소본을 만들지 않습니다 key={}", thumbnailKey);
            return null;
        }
        byte[] jpeg = imageProcessor.toThumbnail(source, maxWidth, maxHeight);
        storageService.put(thumbnailKey, jpeg, "image/jpeg");
        return thumbnailKey;
    }
}
