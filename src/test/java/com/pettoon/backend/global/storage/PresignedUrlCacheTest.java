package com.pettoon.backend.global.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PresignedUrlCacheTest {

    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-11-14T03:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    /** 호출할 때마다 다른 주소를 만들어, 재사용되었는지 주소만 보고 알 수 있게 한다. */
    private static class CountingSigner {
        final AtomicInteger calls = new AtomicInteger();

        String sign(String key) {
            return "https://bucket/" + key + "?sig=" + calls.incrementAndGet();
        }
    }

    @Test
    void 재사용_시간_안에서는_같은_키에_같은_주소를_돌려준다() {
        MutableClock clock = new MutableClock();
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 100, clock);
        CountingSigner signer = new CountingSigner();

        String first = cache.get("dev/a.png", () -> signer.sign("dev/a.png"));
        clock.advance(Duration.ofMinutes(29));
        String second = cache.get("dev/a.png", () -> signer.sign("dev/a.png"));

        assertThat(second).isEqualTo(first);
        assertThat(signer.calls).hasValue(1);
    }

    @Test
    void 재사용_시간이_지나면_새_주소를_만든다() {
        MutableClock clock = new MutableClock();
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 100, clock);
        CountingSigner signer = new CountingSigner();

        String first = cache.get("dev/a.png", () -> signer.sign("dev/a.png"));
        clock.advance(Duration.ofMinutes(30));
        String second = cache.get("dev/a.png", () -> signer.sign("dev/a.png"));

        assertThat(second).isNotEqualTo(first);
        assertThat(signer.calls).hasValue(2);
    }

    @Test
    void 키가_다르면_주소도_따로_만든다() {
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 100, new MutableClock());
        CountingSigner signer = new CountingSigner();

        String a = cache.get("dev/a.png", () -> signer.sign("dev/a.png"));
        String b = cache.get("dev/b.png", () -> signer.sign("dev/b.png"));

        assertThat(a).contains("dev/a.png");
        assertThat(b).contains("dev/b.png");
        assertThat(signer.calls).hasValue(2);
    }

    @Test
    void 재사용_시간이_0이면_매번_새로_만든다() {
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ZERO, 100, new MutableClock());
        CountingSigner signer = new CountingSigner();

        String first = cache.get("dev/a.png", () -> signer.sign("dev/a.png"));
        String second = cache.get("dev/a.png", () -> signer.sign("dev/a.png"));

        assertThat(second).isNotEqualTo(first);
        assertThat(signer.calls).hasValue(2);
        assertThat(cache.size()).isZero();
    }

    @Test
    void 서명이_실패하면_저장하지_않고_예외를_그대로_던진다() {
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 100, new MutableClock());

        assertThatThrownBy(() -> cache.get("dev/a.png", () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class).hasMessage("boom");
        assertThat(cache.size()).isZero();

        CountingSigner signer = new CountingSigner();
        assertThat(cache.get("dev/a.png", () -> signer.sign("dev/a.png"))).endsWith("sig=1");
    }

    @Test
    void 저장_개수가_한도를_넘지_않는다() {
        MutableClock clock = new MutableClock();
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 3, clock);
        CountingSigner signer = new CountingSigner();

        for (int i = 0; i < 10; i++) {
            String key = "dev/" + i + ".png";
            cache.get(key, () -> signer.sign(key));
            clock.advance(Duration.ofSeconds(1));
        }

        assertThat(cache.size()).isLessThanOrEqualTo(3);
    }

    @Test
    void 한도에_닿으면_만료된_것부터_정리한다() {
        MutableClock clock = new MutableClock();
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 2, clock);
        CountingSigner signer = new CountingSigner();

        cache.get("dev/old1.png", () -> signer.sign("dev/old1.png"));
        cache.get("dev/old2.png", () -> signer.sign("dev/old2.png"));
        clock.advance(Duration.ofMinutes(31));
        String fresh = cache.get("dev/new.png", () -> signer.sign("dev/new.png"));

        // 새 주소가 저장되어, 곧바로 다시 불러도 같은 주소
        assertThat(cache.get("dev/new.png", () -> signer.sign("dev/new.png"))).isEqualTo(fresh);
        assertThat(cache.size()).isLessThanOrEqualTo(2);
    }

    @Test
    void 가장_오래된_것을_밀어내도_최근_것은_유지한다() {
        MutableClock clock = new MutableClock();
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 2, clock);
        CountingSigner signer = new CountingSigner();

        cache.get("dev/1.png", () -> signer.sign("dev/1.png"));
        clock.advance(Duration.ofSeconds(1));
        cache.get("dev/2.png", () -> signer.sign("dev/2.png"));
        clock.advance(Duration.ofSeconds(1));
        String third = cache.get("dev/3.png", () -> signer.sign("dev/3.png"));   // 1번이 밀려남

        assertThat(cache.get("dev/3.png", () -> signer.sign("dev/3.png"))).isEqualTo(third);
        int before = signer.calls.get();
        cache.get("dev/2.png", () -> signer.sign("dev/2.png"));
        assertThat(signer.calls).hasValue(before);   // 2번은 남아 있어 다시 만들지 않음
    }

    @Test
    void 동시에_같은_키를_요청해도_한_번만_서명한다() throws Exception {
        PresignedUrlCache cache = new PresignedUrlCache(Duration.ofMinutes(30), 100, new MutableClock());
        AtomicInteger signCalls = new AtomicInteger();
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return cache.get("dev/a.png", () -> {
                        signCalls.incrementAndGet();
                        return "https://bucket/dev/a.png?sig=1";
                    });
                }));
            }
            start.countDown();
            for (Future<String> result : results) {
                assertThat(result.get(5, TimeUnit.SECONDS)).isEqualTo("https://bucket/dev/a.png?sig=1");
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(signCalls).hasValue(1);
    }

    @Test
    void 재사용_시간이_음수이거나_한도가_1보다_작으면_만들_수_없다() {
        assertThatThrownBy(() -> new PresignedUrlCache(Duration.ofMinutes(-1), 100, new MutableClock()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PresignedUrlCache(Duration.ofMinutes(30), 0, new MutableClock()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
