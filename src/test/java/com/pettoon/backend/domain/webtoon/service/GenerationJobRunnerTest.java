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
    void 호출_전에_중단된_건은_이미지_생성을_호출하지_않는다() {   // 처음 생성 건
        generation.markCanceled();
        when(generationRepository.findByIdForUpdate(77L)).thenReturn(Optional.of(generation));

        runner.run(JOB);

        verifyNoInteractions(imageGenerator);
        verifyNoInteractions(storageService);
        assertThat(generation.getStatus()).isEqualTo("CANCELED");
        assertThat(runner.isCalling(77L)).isFalse();
    }

    /** 컷 사이 흰 띠 10행인 세로 3컷 이미지. 컷 색만 바꿔 부모 결과와 수정 결과를 구분한다. */
    private static byte[] resultPng(Color panelColor) throws IOException {
        BufferedImage image = new BufferedImage(120, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(panelColor);
        g.fillRect(0, 0, 120, 300);
        g.setColor(Color.WHITE);
        g.fillRect(0, 95, 120, 10);
        g.fillRect(0, 195, 120, 10);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private WebtoonGeneration revision() {
        WebtoonGeneration parent = WebtoonGeneration.create(mock(User.class), mock(Pet.class), null, "LINE_ART",
                List.of("s1", "s2", "s3"), LocalDate.of(2026, 10, 28), LocalDateTime.of(2026, 10, 28, 13, 0));
        WebtoonGeneration revision = WebtoonGeneration.createRevision(parent, 2, "창밖",
                LocalDateTime.of(2026, 10, 28, 14, 30));
        org.springframework.test.util.ReflectionTestUtils.setField(revision, "id", 88L);
        return revision;
    }

    private static final List<String> PARENT_CUTS = List.of(
            "dev/webtoon-result/1/6/cut-1.png", "dev/webtoon-result/1/6/cut-2.png", "dev/webtoon-result/1/6/cut-3.png");

    private GenerationJobRunner.RevisionJob revisionJob(String sourceKey) {
        return new GenerationJobRunner.RevisionJob(88L, 1L, "dev/webtoon-result/1/6/merged.png", PARENT_CUTS,
                sourceKey, 2, "revise prompt");
    }

    /** 부모의 완성 이미지와 컷 파일을 저장소에 있는 것처럼 꾸미고, 부모 컷 바이트를 돌려준다. */
    private List<byte[]> stubParentFiles(byte[] parentMerged) {
        List<byte[]> parentCuts = new ImageProcessor().splitPanels(parentMerged).cuts();
        // 시험마다 읽는 파일이 다르다(고치는 컷의 부모 파일은 안 읽고, 실패하는 시험은 거의 안 읽음)
        lenient().when(storageService.get("dev/webtoon-result/1/6/merged.png")).thenReturn(parentMerged);
        for (int i = 0; i < 3; i++) {
            lenient().when(storageService.get(PARENT_CUTS.get(i))).thenReturn(parentCuts.get(i));
        }
        return parentCuts;
    }

    @Test
    void 컷_수정은_원본_사진과_완성_이미지를_보내고_고친_컷만_교체해_저장한다() throws IOException {
        WebtoonGeneration revision = revision();
        when(generationRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(revision));
        byte[] parentMerged = resultPng(new Color(60, 120, 200));
        List<byte[]> parentCuts = stubParentFiles(parentMerged);
        BufferedImage photo = new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream photoBytes = new ByteArrayOutputStream();
        ImageIO.write(photo, "png", photoBytes);
        when(storageService.get("dev/webtoon-source/1/b.jpg")).thenReturn(photoBytes.toByteArray());
        byte[] edited = resultPng(new Color(200, 60, 60));
        List<byte[]> editedCuts = new ImageProcessor().splitPanels(edited).cuts();
        org.mockito.ArgumentCaptor<List<ImageGenerator.EditImage>> sent = org.mockito.ArgumentCaptor.forClass(List.class);
        when(imageGenerator.edit(sent.capture(), anyString())).thenReturn(edited);

        runner.runRevision(revisionJob("dev/webtoon-source/1/b.jpg"));

        // 완성 이미지와 원본 사진 2장을 보냄 (첫 이미지가 고칠 대상)
        assertThat(sent.getValue()).hasSize(2);
        assertThat(sent.getValue().get(0).content()).isEqualTo(parentMerged);
        assertThat(sent.getValue().get(0).mimeType()).isEqualTo("image/png");
        assertThat(sent.getValue().get(1).mimeType()).isEqualTo("image/jpeg");

        String folder = "dev/webtoon-result/1/88/";
        org.mockito.ArgumentCaptor<byte[]> cut1 = org.mockito.ArgumentCaptor.forClass(byte[].class);
        org.mockito.ArgumentCaptor<byte[]> cut2 = org.mockito.ArgumentCaptor.forClass(byte[].class);
        org.mockito.ArgumentCaptor<byte[]> cut3 = org.mockito.ArgumentCaptor.forClass(byte[].class);
        org.mockito.ArgumentCaptor<byte[]> merged = org.mockito.ArgumentCaptor.forClass(byte[].class);
        verify(storageService).put(eq(folder + "cut-1.png"), cut1.capture(), eq("image/png"));
        verify(storageService).put(eq(folder + "cut-2.png"), cut2.capture(), eq("image/png"));
        verify(storageService).put(eq(folder + "cut-3.png"), cut3.capture(), eq("image/png"));
        verify(storageService).put(eq(folder + "merged.png"), merged.capture(), eq("image/png"));
        assertThat(cut1.getValue()).as("다른 컷은 부모 파일 그대로").isEqualTo(parentCuts.get(0));
        assertThat(cut3.getValue()).isEqualTo(parentCuts.get(2));
        assertThat(cut2.getValue()).as("고친 컷만 수정 결과에서").isEqualTo(editedCuts.get(1));

        // 합성 이미지: 컷 높이 합 + 띠 10행 x 2
        BufferedImage stacked = ImageIO.read(new java.io.ByteArrayInputStream(merged.getValue()));
        int cutHeights = parentCuts.get(0) == null ? 0 : 95 + 90 + 95;
        assertThat(stacked.getHeight()).isEqualTo(cutHeights + 20);

        assertThat(revision.getStatus()).isEqualTo("SUCCEEDED");
        assertThat(revision.getResultImageUrl()).isEqualTo(folder + "merged.png");
        assertThat(revision.getResultCutImageUrls())
                .containsExactly(folder + "cut-1.png", folder + "cut-2.png", folder + "cut-3.png");
    }

    @Test
    void 완성된_결과에서_수정은_완성_이미지만_보낸다() throws IOException {
        when(generationRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(revision()));
        stubParentFiles(resultPng(new Color(60, 120, 200)));
        org.mockito.ArgumentCaptor<List<ImageGenerator.EditImage>> sent = org.mockito.ArgumentCaptor.forClass(List.class);
        when(imageGenerator.edit(sent.capture(), anyString())).thenReturn(resultPng(new Color(200, 60, 60)));

        runner.runRevision(revisionJob(null));

        assertThat(sent.getValue()).hasSize(1);
        verify(storageService, never()).get("dev/webtoon-source/1/b.jpg");
    }

    @Test
    void 수정_호출이_실패하면_FAILED가_되고_수정_건은_한도에_남는다() throws IOException {
        WebtoonGeneration revision = revision();
        when(generationRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(revision));
        stubParentFiles(resultPng(new Color(60, 120, 200)));
        when(imageGenerator.edit(any(), anyString())).thenThrow(new AiCallException("down", 503, false));

        runner.runRevision(revisionJob(null));

        assertThat(revision.getStatus()).isEqualTo("FAILED");
        assertThat(revision.getErrorMessage()).isEqualTo(GenerationJobRunner.MESSAGE_FAILED);
        assertThat(revision.getAiRequestedAt()).isNotNull();
        verify(storageService, never()).put(anyString(), any(), anyString());
    }

    @Test
    void 호출_전에_중단된_수정은_이미지_생성을_호출하지_않는다() {
        when(generationRepository.findByIdForUpdate(88L)).thenReturn(Optional.empty());   // 중단하면서 행을 지운 경우

        runner.runRevision(revisionJob(null));

        verifyNoInteractions(imageGenerator);
        verifyNoInteractions(storageService);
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
