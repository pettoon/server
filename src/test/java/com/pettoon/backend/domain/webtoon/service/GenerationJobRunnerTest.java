package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.global.ai.AiCallException;
import com.pettoon.backend.global.ai.ImageGenerator;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.image.ImageProcessor;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.UploadProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GenerationJobRunnerTest {

    private static final GenerationJobRunner.Job JOB =
            new GenerationJobRunner.Job(77L, 1L, new byte[] {1, 2, 3}, "prompt");

    @Mock private ImageGenerator imageGenerator;
    @Mock private StorageService storageService;
    @Mock private WebtoonGenerationRepository generationRepository;
    @Mock private PlatformTransactionManager transactionManager;

    private WebtoonGeneration generation;
    private GenerationJobRunner runner;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        generation = WebtoonGeneration.create(mock(User.class), mock(Pet.class), null, "LINE_ART",
                List.of("a", "b", "c"), LocalDate.of(2026, 10, 28), LocalDateTime.of(2026, 10, 28, 14, 30));
        runner = new GenerationJobRunner(Runnable::run, imageGenerator, new ImageProcessor(), storageService,
                new UploadProperties("dev", 10_485_760, 5), generationRepository, transactionManager);
    }

    /** 흰 띠 2개가 있는 세로 3컷 결과 이미지 */
    private static byte[] resultPng() throws IOException {
        BufferedImage image = new BufferedImage(120, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(60, 120, 200));
        g.fillRect(0, 0, 120, 300);
        g.setColor(Color.WHITE);
        g.fillRect(0, 95, 120, 10);
        g.fillRect(0, 195, 120, 10);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    void 성공하면_합성_원본과_컷_3장을_올리고_SUCCEEDED로_저장한다() throws IOException {
        when(imageGenerator.generate(JOB.mergedJpeg(), "prompt")).thenReturn(resultPng());
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));

        runner.run(JOB);

        String folder = "dev/webtoon-result/1/77/";
        verify(storageService).put(eq(folder + "merged.png"), any(), eq("image/png"));
        verify(storageService).put(eq(folder + "cut-1.png"), any(), eq("image/png"));
        verify(storageService).put(eq(folder + "cut-2.png"), any(), eq("image/png"));
        verify(storageService).put(eq(folder + "cut-3.png"), any(), eq("image/png"));
        assertThat(generation.getStatus()).isEqualTo("SUCCEEDED");
        assertThat(generation.getResultImageUrl()).isEqualTo(folder + "merged.png");
        assertThat(generation.getResultCutImageUrls())
                .containsExactly(folder + "cut-1.png", folder + "cut-2.png", folder + "cut-3.png");
        assertThat(generation.getAiRequestedAt()).as("성공해도 한도에는 그대로 포함").isNotNull();
    }

    @Test
    void 안전_정책으로_거부되면_안내_문구와_함께_FAILED가_되고_한도에는_남는다() {
        when(imageGenerator.generate(any(), anyString())).thenThrow(new AiCallException("blocked", 400, true));
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));

        runner.run(JOB);

        assertThat(generation.getStatus()).isEqualTo("FAILED");
        assertThat(generation.getErrorMessage()).isEqualTo(GenerationJobRunner.MESSAGE_REJECTED);
        assertThat(generation.getAiRequestedAt()).isNotNull();
        verify(storageService, never()).put(anyString(), any(), anyString());
    }

    @Test
    void 일반_호출_실패는_일반_문구로_FAILED가_된다() {
        when(imageGenerator.generate(any(), anyString())).thenThrow(new AiCallException("down", 503, false));
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));

        runner.run(JOB);

        assertThat(generation.getStatus()).isEqualTo("FAILED");
        assertThat(generation.getErrorMessage()).isEqualTo(GenerationJobRunner.MESSAGE_FAILED);
    }

    @Test
    void 업로드_도중_실패하면_이미_올린_파일을_지우고_FAILED가_된다() throws IOException {
        when(imageGenerator.generate(any(), anyString())).thenReturn(resultPng());
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));
        lenient().doThrow(new CustomException(CustomErrorCode.STORAGE_ERROR))
                .when(storageService).put(eq("dev/webtoon-result/1/77/cut-2.png"), any(), anyString());

        runner.run(JOB);

        assertThat(generation.getStatus()).isEqualTo("FAILED");
        verify(storageService).delete("dev/webtoon-result/1/77/merged.png");
        verify(storageService).delete("dev/webtoon-result/1/77/cut-1.png");
        verify(storageService, never()).delete("dev/webtoon-result/1/77/cut-3.png");
    }

    @Test
    void 호출_전에_중단된_건은_이미지_생성을_호출하지_않는다() {
        generation.markCanceled();
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));

        runner.run(JOB);

        verifyNoInteractions(imageGenerator);
        verifyNoInteractions(storageService);
        assertThat(generation.getStatus()).isEqualTo("CANCELED");
        assertThat(runner.isCalling(77L)).isFalse();
    }

    @Test
    void 호출하는_동안에만_호출_중으로_표시된다() throws IOException {
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));
        boolean[] callingDuringCall = new boolean[1];
        when(imageGenerator.generate(any(), anyString())).thenAnswer(invocation -> {
            callingDuringCall[0] = runner.isCalling(77L);
            return resultPng();
        });

        runner.run(JOB);

        assertThat(callingDuringCall[0]).isTrue();
        assertThat(runner.isCalling(77L)).isFalse();
    }

    @Test
    void 호출_중에_중단된_건은_결과를_버리고_올린_파일을_지운다() throws IOException {
        when(imageGenerator.generate(any(), anyString())).thenAnswer(invocation -> {
            generation.markCanceled();   // 호출하는 동안 사용자가 중단
            return resultPng();
        });
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));

        runner.run(JOB);

        assertThat(generation.getStatus()).isEqualTo("CANCELED");
        assertThat(generation.getResultImageUrl()).isNull();
        assertThat(generation.getAiRequestedAt()).as("호출했으니 한도에 남는다").isNotNull();
        for (String name : List.of("merged", "cut-1", "cut-2", "cut-3")) {
            verify(storageService).delete("dev/webtoon-result/1/77/" + name + ".png");
        }
    }
}
