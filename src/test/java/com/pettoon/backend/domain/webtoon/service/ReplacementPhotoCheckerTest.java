package com.pettoon.backend.domain.webtoon.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ReplacementPhotoCheckerTest {

    private static final Long USER_ID = 1L;
    private static final String KEY = "dev/webtoon-source/1/new.jpg";
    private static final byte[] BYTES = {1, 2, 3};
    private static final byte[] MERGED = {9, 9};

    private final FileService fileService = mock(FileService.class);
    private final StorageService storageService = mock(StorageService.class);
    private final ImageProcessor imageProcessor = mock(ImageProcessor.class);
    private final AnimalClassifier animalClassifier = mock(AnimalClassifier.class);
    private final ReplacementPhotoChecker checker =
            new ReplacementPhotoChecker(fileService, storageService, imageProcessor, animalClassifier);

    private final BufferedImage image = new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB);

    @BeforeEach
    void setUp() {
        when(storageService.exists(KEY)).thenReturn(true);
        when(storageService.get(KEY)).thenReturn(BYTES);
        when(imageProcessor.toPanel(any(byte[].class), anyInt(), anyInt())).thenReturn(image);
        when(imageProcessor.fit(any(BufferedImage.class), anyInt(), anyInt())).thenReturn(image);
        when(imageProcessor.mergeVertical(any())).thenReturn(MERGED);
    }

    private static void assertCode(Runnable action, CustomErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(CustomException.class, e ->
                assertThat(e.getCustomErrorCode()).isEqualTo(code));
    }

    @Test
    void 동물_사진이면_통과하고_같은_사진_3장을_이어_붙여_판별한다() {
        when(animalClassifier.classify(MERGED)).thenReturn(List.of(
                PhotoCategory.ANIMAL_PHOTO, PhotoCategory.ANIMAL_PHOTO, PhotoCategory.ANIMAL_PHOTO));

        assertThatCode(() -> checker.check(USER_ID, KEY, 2)).doesNotThrowAnyException();

        verify(fileService).requireOwnedKey(USER_ID, FilePurpose.WEBTOON_SOURCE, KEY);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<BufferedImage>> merged = ArgumentCaptor.forClass(List.class);
        verify(imageProcessor).mergeVertical(merged.capture());
        assertThat(merged.getValue()).hasSize(3).allMatch(photo -> photo == image);
    }

    @Test
    void 동물_사진이_아니면_컷_번호와_함께_422이다() {
        when(animalClassifier.classify(MERGED)).thenReturn(List.of(
                PhotoCategory.TOY_OR_DRAWING, PhotoCategory.TOY_OR_DRAWING, PhotoCategory.TOY_OR_DRAWING));

        assertThatThrownBy(() -> checker.check(USER_ID, KEY, 3))
                .isInstanceOfSatisfying(CustomException.class, e -> {
                    assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.NOT_ANIMAL_PHOTO);
                    assertThat(e.getData()).isEqualTo(Map.of("invalidCuts", List.of(3)));
                });
    }

    @Test
    void 올라오지_않은_사진이면_판별하지_않고_1006이다() {
        when(storageService.exists(KEY)).thenReturn(false);

        assertCode(() -> checker.check(USER_ID, KEY, 1), CustomErrorCode.INVALID_FILE_KEY);

        verifyNoInteractions(animalClassifier);
    }

    @Test
    void 내_사진_키가_아니면_그대로_거절한다() {
        doThrow(new CustomException(CustomErrorCode.INVALID_FILE_KEY))
                .when(fileService).requireOwnedKey(USER_ID, FilePurpose.WEBTOON_SOURCE, KEY);

        assertCode(() -> checker.check(USER_ID, KEY, 1), CustomErrorCode.INVALID_FILE_KEY);

        verify(storageService, never()).get(any());
        verifyNoInteractions(animalClassifier);
    }

    @Test
    void 판별_호출이_실패하면_AI_서비스_오류이다() {
        when(animalClassifier.classify(MERGED)).thenThrow(new AiCallException("timeout", 0, false));

        assertCode(() -> checker.check(USER_ID, KEY, 1), CustomErrorCode.AI_SERVICE_ERROR);
    }
}
