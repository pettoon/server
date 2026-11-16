package com.pettoon.backend.global.image;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.storage.StorageService;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 목록용 축소본이 생기기 전에 저장된 만화·프로필 사진에 축소본을 채운다.
 *
 * <p>서버가 시작된 뒤 백그라운드 스레드에서 한 번 돈다. 이미 채워져 있으면 조회 두 번으로 끝난다.
 * 축소본이 없는 행은 목록에 원본이 나가므로, 이 작업이 늦거나 실패해도 화면은 지금과 같게 동작한다.
 * 끄려면 {@code pettoon.thumbnail.backfill=false} (환경변수 {@code PETTOON_THUMBNAIL_BACKFILL=false}).
 *
 * <ul>
 *   <li>한 건씩 처리하고, 건마다 짧게 쉰다. 작은 서버(2GiB)에서 이미지를 한꺼번에 읽어 요청 처리를 방해하지 않기 위해서다.</li>
 *   <li>원본 파일이 없는 행(시험용 시드 데이터 등)은 건너뛴다. 키가 비어 있으니 다음 시작 때 다시 확인한다.</li>
 *   <li>키를 저장할 때 이미지가 그대로이고 축소본 키가 비어 있는 경우에만 바꾼다. 작업 중에 사용자가 이미지를 바꿔도
 *       새 이미지에 이전 축소본이 붙지 않는다.</li>
 *   <li>저장소 권한·네트워크 문제처럼 계속 실패하면 {@value #MAX_CONSECUTIVE_FAILURES}건 연속 실패에서 멈추고 로그를 남긴다.</li>
 *   <li>어떤 오류도 서버 시작과 요청 처리에 영향을 주지 않는다.</li>
 * </ul>
 */
@Slf4j
@Component
public class ThumbnailBackfill {

    static final int BATCH_SIZE = 50;
    static final int MAX_CONSECUTIVE_FAILURES = 10;
    private static final Duration DEFAULT_PAUSE = Duration.ofMillis(100);

    /** 처리 결과 개수: created 만듦, skipped 건너뜀(원본 없음·그 사이 변경), failed 실패 */
    public record Counts(int created, int skipped, int failed) {
    }

    public record Result(Counts webtoons, Counts pets) {
    }

    private enum Outcome { CREATED, SKIPPED, FAILED }

    private final WebtoonRepository webtoonRepository;
    private final PetRepository petRepository;
    private final StorageService storageService;
    private final ImageThumbnailService thumbnailService;
    private final TransactionTemplate transaction;
    private final boolean enabled;
    private final Duration pause;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Autowired
    public ThumbnailBackfill(WebtoonRepository webtoonRepository,
                             PetRepository petRepository,
                             StorageService storageService,
                             ImageThumbnailService thumbnailService,
                             PlatformTransactionManager transactionManager,
                             @Value("${pettoon.thumbnail.backfill:true}") boolean enabled) {
        this(webtoonRepository, petRepository, storageService, thumbnailService, transactionManager, enabled,
                DEFAULT_PAUSE);
    }

    ThumbnailBackfill(WebtoonRepository webtoonRepository,
                      PetRepository petRepository,
                      StorageService storageService,
                      ImageThumbnailService thumbnailService,
                      PlatformTransactionManager transactionManager,
                      boolean enabled,
                      Duration pause) {
        this.webtoonRepository = webtoonRepository;
        this.petRepository = petRepository;
        this.storageService = storageService;
        this.thumbnailService = thumbnailService;
        this.transaction = new TransactionTemplate(transactionManager);
        this.enabled = enabled;
        this.pause = pause;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        startInBackground();
    }

    /** 꺼져 있거나 이미 돌고 있으면 시작하지 않고 null을 돌려준다. 시작했으면 그 스레드를 돌려준다. */
    Thread startInBackground() {
        if (!enabled || !running.compareAndSet(false, true)) {
            return null;
        }
        // 데몬 스레드: 서버를 끌 때 이 작업이 종료를 막지 않는다. 건마다 DB 갱신이 따로라 중간에 끊겨도 안전하다.
        Thread thread = new Thread(() -> {
            try {
                run();
            } catch (RuntimeException e) {
                log.error("축소본 채우기가 오류로 멈췄습니다. 서버 동작에는 영향이 없습니다.", e);
            } finally {
                running.set(false);
            }
        }, "thumbnail-backfill");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    /** 만화와 프로필 사진의 축소본을 채운다. 한쪽이 오류로 멈춰도 다른 쪽은 이어서 한다. */
    public Result run() {
        Counts webtoons = safely("만화", this::backfillWebtoons);
        Counts pets = safely("프로필 사진", this::backfillPets);
        if (webtoons.created() + webtoons.failed() + pets.created() + pets.failed() > 0) {
            log.info("축소본 채우기를 마쳤습니다. 만화 [{}], 프로필 사진 [{}]", describe(webtoons), describe(pets));
        }
        return new Result(webtoons, pets);
    }

    private Counts safely(String what, Supplier<Counts> work) {
        try {
            return work.get();
        } catch (RuntimeException e) {
            log.error("{} 축소본 채우기가 오류로 멈췄습니다.", what, e);
            return new Counts(0, 0, 0);
        }
    }

    private static String describe(Counts counts) {
        return "만듦 " + counts.created() + ", 건너뜀 " + counts.skipped() + ", 실패 " + counts.failed();
    }

    private Counts backfillWebtoons() {
        return backfill("만화",
                lastId -> webtoonRepository.findWithoutThumbnail(lastId, PageRequest.of(0, BATCH_SIZE)),
                Webtoon::getId,
                this::backfillWebtoon);
    }

    private Counts backfillPets() {
        return backfill("프로필 사진",
                lastId -> petRepository.findWithoutProfileThumbnail(lastId, PageRequest.of(0, BATCH_SIZE)),
                Pet::getId,
                this::backfillPet);
    }

    /**
     * 축소본이 없는 행을 id 순서로 한 페이지씩 가져와 한 건씩 처리한다. 마지막으로 본 id부터 이어서 읽으므로
     * 건너뛴 행(키가 계속 비어 있는)을 같은 실행에서 되풀이해 읽지 않는다.
     */
    private <T> Counts backfill(String what, LongFunction<List<T>> fetch, ToLongFunction<T> idOf,
                                Function<T, Outcome> process) {
        long lastId = 0;
        int created = 0;
        int skipped = 0;
        int failed = 0;
        int consecutiveFailures = 0;
        while (true) {
            List<T> batch = fetch.apply(lastId);
            if (batch.isEmpty()) {
                break;
            }
            for (T item : batch) {
                lastId = Math.max(lastId, idOf.applyAsLong(item));
                switch (process.apply(item)) {
                    case CREATED -> {
                        created++;
                        consecutiveFailures = 0;
                    }
                    case SKIPPED -> skipped++;
                    case FAILED -> {
                        failed++;
                        if (++consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                            log.error("{} 축소본 만들기가 {}건 연속 실패해 멈춥니다. 저장소 권한과 연결을 확인하세요.",
                                    what, MAX_CONSECUTIVE_FAILURES);
                            return new Counts(created, skipped, failed);
                        }
                    }
                }
                if (!pauseBetweenItems()) {
                    return new Counts(created, skipped, failed);
                }
            }
        }
        return new Counts(created, skipped, failed);
    }

    private Outcome backfillWebtoon(Webtoon webtoon) {
        String imageKey = webtoon.getImageUrl();
        if (imageKey == null || imageKey.isBlank()) {
            return Outcome.SKIPPED;
        }
        try {
            if (!storageService.exists(imageKey)) {
                log.info("원본 파일이 없어 만화 축소본을 만들지 않습니다. webtoonId={} key={}", webtoon.getId(), imageKey);
                return Outcome.SKIPPED;
            }
            String thumbnailKey = thumbnailService.createWebtoonThumbnail(imageKey);
            if (thumbnailKey == null) {
                return Outcome.FAILED;   // 이유는 ImageThumbnailService가 남겼다
            }
            Integer updated = transaction.execute(
                    status -> webtoonRepository.setThumbnailKey(webtoon.getId(), imageKey, thumbnailKey));
            if (updated == null || updated == 0) {
                log.info("만화 이미지가 그 사이 바뀌었거나 이미 채워져 키를 저장하지 않았습니다. webtoonId={}", webtoon.getId());
                return Outcome.SKIPPED;
            }
            return Outcome.CREATED;
        } catch (RuntimeException e) {
            log.warn("만화 축소본 채우기 실패 webtoonId={} key={} : {}", webtoon.getId(), imageKey, e.toString());
            return Outcome.FAILED;
        }
    }

    private Outcome backfillPet(Pet pet) {
        String imageKey = pet.getProfileImageKey();
        if (imageKey == null || imageKey.isBlank()) {
            return Outcome.SKIPPED;
        }
        try {
            if (!storageService.exists(imageKey)) {
                log.info("원본 파일이 없어 프로필 축소본을 만들지 않습니다. petId={} key={}", pet.getId(), imageKey);
                return Outcome.SKIPPED;
            }
            String thumbnailKey = thumbnailService.createProfileThumbnail(imageKey, storageService.get(imageKey));
            if (thumbnailKey == null) {
                return Outcome.FAILED;
            }
            Integer updated = transaction.execute(
                    status -> petRepository.setProfileThumbnailKey(pet.getId(), imageKey, thumbnailKey));
            if (updated == null || updated == 0) {
                log.info("프로필 사진이 그 사이 바뀌었거나 이미 채워져 키를 저장하지 않았습니다. petId={}", pet.getId());
                return Outcome.SKIPPED;
            }
            return Outcome.CREATED;
        } catch (RuntimeException e) {
            log.warn("프로필 축소본 채우기 실패 petId={} key={} : {}", pet.getId(), imageKey, e.toString());
            return Outcome.FAILED;
        }
    }

    /** 건 사이에 잠깐 쉰다. 서버가 꺼지는 중이라 스레드가 중단되면 false를 돌려주고 작업을 멈춘다. */
    private boolean pauseBetweenItems() {
        if (pause.isZero()) {
            return !Thread.currentThread().isInterrupted();
        }
        try {
            Thread.sleep(pause.toMillis());
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
