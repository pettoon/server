package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.file.dto.FilePurpose;
import com.pettoon.backend.domain.file.service.FileService;
import com.pettoon.backend.global.ai.AiCallException;
import com.pettoon.backend.global.ai.AnimalClassifier;
import com.pettoon.backend.global.ai.PhotoCategory;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.image.ImageProcessor;
import com.pettoon.backend.global.storage.StorageService;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 원본 이미지 변경 수정(E-1)에서 새로 올린 사진을 검사한다. 만화 생성(D-1)의 사진 규칙과 같다.
 * 내 폴더에 서버가 만든 이름의 파일인지, 올라와 있는지, 동물 사진인지 확인한다.
 * 동물 판별기는 사진 3장을 받으므로 같은 사진을 3번 이어 붙여 보낸다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReplacementPhotoChecker {

    private static final int PANEL_WIDTH = 768;
    private static final int PANEL_HEIGHT = 384;
    private static final int CLASSIFY_WIDTH = 512;
    private static final int CLASSIFY_HEIGHT = 256;

    private final FileService fileService;
    private final StorageService storageService;
    private final ImageProcessor imageProcessor;
    private final AnimalClassifier animalClassifier;

    /**
     * @param cutIndex 사진을 바꿀 컷 번호(1~3). 동물 사진이 아닐 때 응답의 invalidCuts에 담는다.
     * @throws CustomException 1006(내 파일이 아님·올라와 있지 않음), 4002(동물 사진이 아님), 판별 호출 실패
     */
    public void check(Long userId, String key, int cutIndex) {
        fileService.requireOwnedKey(userId, FilePurpose.WEBTOON_SOURCE, key);
        if (!storageService.exists(key)) {
            throw new CustomException(CustomErrorCode.INVALID_FILE_KEY, "업로드되지 않은 사진이에요.");
        }

        // 읽을 수 없는 사진이면 toPanel이 INVALID_IMAGE로 거절한다
        BufferedImage photo = imageProcessor.fit(
                imageProcessor.toPanel(storageService.get(key), PANEL_WIDTH, PANEL_HEIGHT),
                CLASSIFY_WIDTH, CLASSIFY_HEIGHT);
        byte[] classifyJpeg = imageProcessor.mergeVertical(List.of(photo, photo, photo));

        List<PhotoCategory> categories;
        try {
            categories = animalClassifier.classify(classifyJpeg);
        } catch (AiCallException e) {
            log.error("동물 판별 호출 실패 status={} : {}", e.getStatus(), e.getMessage());
            throw new CustomException(CustomErrorCode.AI_SERVICE_ERROR);
        }
        if (categories.isEmpty() || categories.get(0) != PhotoCategory.ANIMAL_PHOTO) {
            throw new CustomException(CustomErrorCode.NOT_ANIMAL_PHOTO, Map.of("invalidCuts", List.of(cutIndex)));
        }
    }
}
