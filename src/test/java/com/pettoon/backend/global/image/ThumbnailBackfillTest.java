package com.pettoon.backend.global.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.support.InMemoryStorageService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

/** 기존 데이터에 축소본을 채우는 작업. 저장소는 메모리 가짜를, 축소본 생성은 실제 처리기를 쓴다. */
class ThumbnailBackfillTest {

    private static final String MERGED_1 = "dev/webtoon-result/1/10/merged.png";
    private static final String MERGED_2 = "dev/webtoon-result/1/11/merged.png";
    private static final String MERGED_3 = "dev/webtoon-result/1/12/merged.png";

    private WebtoonRepository webtoonRepository;
    private PetRepository petRepository;
    private InMemoryStorageService storage;

    @BeforeEach
    void setUp() {
        webtoonRepository = mock(WebtoonRepository.class);
        petRepository = mock(PetRepository.class);
        storage = new InMemoryStorageService();
        // 기본값: 할 일이 없다. 각 테스트가 필요한 조회만 다시 정한다.
        when(webtoonRepository.findWithoutThumbnail(anyLong(), any(Pageable.class))).thenReturn(List.of());
        when(petRepository.findWithoutProfileThumbnail(anyLong(), any(Pageable.class))).thenReturn(List.of());
    }

    private ThumbnailBackfill backfill(com.pettoon.backend.global.storage.StorageService storageService, boolean enabled) {
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        ImageThumbnailService thumbnails = new ImageThumbnailService(storageService, new ImageProcessor());
        return new ThumbnailBackfill(webtoonRepository, petRepository, storageService, thumbnails,
                transactionManager, enabled, Duration.ZERO);
    }

    private ThumbnailBackfill backfill() {
        return backfill(storage, true);
    }

    private static Webtoon webtoon(long id, String imageKey) {
        Webtoon webtoon = Webtoon.create(null, null, imageKey, "글", List.of(), LocalDate.of(2026, 11, 5));
        ReflectionTestUtils.setField(webtoon, "id", id);
        return webtoon;
    }

    private static Pet pet(long id, String imageKey) {
        Pet pet = Pet.create(null, "초코", PetSpecies.DOG, "믹스", PetGender.MALE, LocalDate.of(2020, 1, 1), imageKey);
        ReflectionTestUtils.setField(pet, "id", id);
        return pet;
    }

    private static byte[] image(int width, int height, String format) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(40, 120, 200));
        g.fillRect(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    private static BufferedImage decode(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    // ---------- 만화 ----------

    @Test
    void 축소본이_없는_만화에_축소본을_만들어_저장하고_키를_기록한다() throws IOException {
        storage.put(MERGED_1, image(1440, 4320, "png"), "image/png");
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, MERGED_1)));
        when(webtoonRepository.setThumbnailKey(1L, MERGED_1, "dev/webtoon-result/1/10/merged-thumb.jpg"))
                .thenReturn(1);

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(1, 0, 0));
        BufferedImage thumb = decode(storage.get("dev/webtoon-result/1/10/merged-thumb.jpg"));
        assertThat(thumb.getWidth()).isEqualTo(720);
        assertThat(thumb.getHeight()).isEqualTo(2160);
        verify(webtoonRepository).setThumbnailKey(1L, MERGED_1, "dev/webtoon-result/1/10/merged-thumb.jpg");
    }

    @Test
    void 원본_파일이_없는_만화는_건너뛰고_아무것도_저장하지_않는다() {
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, "seed/generation-0/result.png")));

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(0, 1, 0));
        assertThat(storage.keys()).isEmpty();
        verify(webtoonRepository, never()).setThumbnailKey(anyLong(), anyString(), anyString());
    }

    @Test
    void 이미지를_읽을_수_없으면_실패로_세고_키를_저장하지_않는다() {
        storage.put(MERGED_1, new byte[] {1, 2, 3}, "image/png");
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, MERGED_1)));

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(0, 0, 1));
        verify(webtoonRepository, never()).setThumbnailKey(anyLong(), anyString(), anyString());
    }

    @Test
    void 저장하는_사이_이미지가_바뀌어_갱신이_0건이면_건너뛴다() throws IOException {
        storage.put(MERGED_1, image(100, 300, "png"), "image/png");
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, MERGED_1)));
        when(webtoonRepository.setThumbnailKey(anyLong(), anyString(), anyString())).thenReturn(0);

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(0, 1, 0));
    }

    @Test
    void 한_건이_저장소_오류를_내도_다음_건을_계속한다() throws IOException {
        InMemoryStorageService spied = spy(new InMemoryStorageService());
        spied.put(MERGED_1, image(100, 300, "png"), "image/png");
        spied.put(MERGED_2, image(100, 300, "png"), "image/png");
        doThrow(new CustomException(CustomErrorCode.STORAGE_ERROR)).when(spied).exists(MERGED_1);
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, MERGED_1), webtoon(2L, MERGED_2)));
        when(webtoonRepository.setThumbnailKey(eq(2L), eq(MERGED_2), anyString())).thenReturn(1);

        ThumbnailBackfill.Result result = backfill(spied, true).run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(1, 0, 1));
    }

    @Test
    void 연속으로_많이_실패하면_나머지를_시도하지_않고_멈춘다() {
        // 권한이나 네트워크 문제처럼 계속 실패하는 상황에서 로그와 요청을 쏟아내지 않는다
        List<Webtoon> webtoons = new ArrayList<>();
        for (long id = 1; id <= 12; id++) {
            String key = "dev/webtoon-result/1/" + id + "/merged.png";
            storage.put(key, new byte[] {9, 9, 9}, "image/png");
            webtoons.add(webtoon(id, key));
        }
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class))).thenReturn(webtoons);

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons().failed()).isEqualTo(ThumbnailBackfill.MAX_CONSECUTIVE_FAILURES);
        assertThat(result.webtoons().created()).isZero();
    }

    @Test
    void 성공하면_연속_실패_횟수가_다시_시작한다() throws IOException {
        // 실패 9번, 성공 1번, 실패 9번 → 연속 10번이 아니므로 모두 처리한다
        List<Webtoon> webtoons = new ArrayList<>();
        for (long id = 1; id <= 19; id++) {
            String key = "dev/webtoon-result/1/" + id + "/merged.png";
            boolean ok = id == 10;
            storage.put(key, ok ? image(100, 300, "png") : new byte[] {9, 9, 9}, "image/png");
            webtoons.add(webtoon(id, key));
        }
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class))).thenReturn(webtoons);
        when(webtoonRepository.setThumbnailKey(eq(10L), anyString(), anyString())).thenReturn(1);

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(1, 0, 18));
    }

    @Test
    void 한_페이지를_넘는_데이터는_마지막_id부터_이어서_조회한다() throws IOException {
        storage.put(MERGED_1, image(100, 300, "png"), "image/png");
        storage.put(MERGED_2, image(100, 300, "png"), "image/png");
        storage.put(MERGED_3, image(100, 300, "png"), "image/png");
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, MERGED_1), webtoon(2L, MERGED_2)));
        when(webtoonRepository.findWithoutThumbnail(eq(2L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(3L, MERGED_3)));
        when(webtoonRepository.setThumbnailKey(anyLong(), anyString(), anyString())).thenReturn(1);

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons().created()).isEqualTo(3);
        verify(webtoonRepository).findWithoutThumbnail(eq(0L), any(Pageable.class));
        verify(webtoonRepository).findWithoutThumbnail(eq(2L), any(Pageable.class));
        verify(webtoonRepository).findWithoutThumbnail(eq(3L), any(Pageable.class));
    }

    @Test
    void 건너뛴_행은_같은_실행에서_다시_조회하지_않는다() {
        // 원본이 없는 행은 키가 계속 비어 있다. 커서가 앞으로 가야 같은 행을 무한히 반복하지 않는다
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(5L, "seed/a.png")));

        backfill().run();

        verify(webtoonRepository).findWithoutThumbnail(eq(0L), any(Pageable.class));
        verify(webtoonRepository).findWithoutThumbnail(eq(5L), any(Pageable.class));
    }

    @Test
    void 이미지_키가_비어_있는_만화는_건너뛴다() {
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, null), webtoon(2L, "  ")));

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(0, 2, 0));
    }

    // ---------- 프로필 사진 ----------

    @Test
    void 프로필_사진에도_같은_방식으로_축소본을_만들어_채운다() throws IOException {
        storage.put("pets/a.jpg", image(1080, 1080, "jpg"), "image/jpeg");
        when(petRepository.findWithoutProfileThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(pet(7L, "pets/a.jpg")));
        when(petRepository.setProfileThumbnailKey(7L, "pets/a.jpg", "pets/a-thumb.jpg")).thenReturn(1);

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.pets()).isEqualTo(new ThumbnailBackfill.Counts(1, 0, 0));
        BufferedImage thumb = decode(storage.get("pets/a-thumb.jpg"));
        assertThat(thumb.getWidth()).isEqualTo(256);
        assertThat(thumb.getHeight()).isEqualTo(256);
    }

    @Test
    void 원본_파일이_없는_프로필_사진은_건너뛴다() {
        when(petRepository.findWithoutProfileThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(pet(7L, "pets/missing.jpg")));

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.pets()).isEqualTo(new ThumbnailBackfill.Counts(0, 1, 0));
        verify(petRepository, never()).setProfileThumbnailKey(anyLong(), anyString(), anyString());
    }

    @Test
    void 읽을_수_없는_프로필_사진은_실패로_센다() {
        storage.put("pets/a.webp", new byte[] {1, 2, 3}, "image/webp");
        when(petRepository.findWithoutProfileThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(pet(7L, "pets/a.webp")));

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.pets()).isEqualTo(new ThumbnailBackfill.Counts(0, 0, 1));
    }

    // ---------- 시작과 중단 ----------

    @Test
    void 할_일이_없으면_조회만_하고_저장소는_건드리지_않는다() {
        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.webtoons()).isEqualTo(new ThumbnailBackfill.Counts(0, 0, 0));
        assertThat(result.pets()).isEqualTo(new ThumbnailBackfill.Counts(0, 0, 0));
        assertThat(storage.keys()).isEmpty();
    }

    @Test
    void 꺼져_있으면_백그라운드_작업을_시작하지_않는다() {
        Thread thread = backfill(storage, false).startInBackground();

        assertThat(thread).isNull();
        verifyNoInteractions(webtoonRepository, petRepository);
    }

    @Test
    void 켜져_있으면_백그라운드에서_끝까지_실행한다() throws Exception {
        storage.put(MERGED_1, image(100, 300, "png"), "image/png");
        when(webtoonRepository.findWithoutThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(webtoon(1L, MERGED_1)));
        when(webtoonRepository.setThumbnailKey(anyLong(), anyString(), anyString())).thenReturn(1);

        Thread thread = backfill().startInBackground();

        assertThat(thread).isNotNull();
        assertThat(thread.isDaemon()).isTrue();   // 서버를 끌 때 이 작업이 종료를 막지 않는다
        thread.join(10_000);
        assertThat(thread.isAlive()).isFalse();
        verify(webtoonRepository).setThumbnailKey(eq(1L), eq(MERGED_1), anyString());
    }

    @Test
    void 작업_중_예외가_나도_서버에_영향을_주지_않는다() throws Exception {
        when(webtoonRepository.findWithoutThumbnail(anyLong(), any(Pageable.class)))
                .thenThrow(new IllegalStateException("column thumbnail_key does not exist"));

        Thread thread = backfill().startInBackground();

        assertThat(thread).isNotNull();
        thread.join(10_000);
        assertThat(thread.isAlive()).isFalse();
    }

    @Test
    void 만화_채우기가_실패해도_프로필_채우기는_이어서_한다() throws IOException {
        when(webtoonRepository.findWithoutThumbnail(anyLong(), any(Pageable.class)))
                .thenThrow(new IllegalStateException("boom"));
        storage.put("pets/a.jpg", image(300, 300, "jpg"), "image/jpeg");
        when(petRepository.findWithoutProfileThumbnail(eq(0L), any(Pageable.class)))
                .thenReturn(List.of(pet(7L, "pets/a.jpg")));
        when(petRepository.setProfileThumbnailKey(anyLong(), anyString(), anyString())).thenReturn(1);

        ThumbnailBackfill.Result result = backfill().run();

        assertThat(result.pets()).isEqualTo(new ThumbnailBackfill.Counts(1, 0, 0));
    }
}
