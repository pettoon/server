package com.pettoon.backend.global.storage;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 읽기용 임시 주소를 키별로 일정 시간 재사용한다.
 *
 * <p>임시 주소에는 서명 시각이 들어 있어 API를 부를 때마다 주소가 달라진다. 앱의 이미지 로더는 주소 전체를
 * 캐시 키로 쓰므로, 같은 사진인데도 새로고침할 때마다 캐시를 못 쓰고 다시 내려받는다. 같은 키에는 같은 주소를
 * 돌려주면 이미 받은 이미지를 다시 받지 않는다.
 *
 * <p>주소를 만든 시각부터 {@code reuse}가 지나면 새로 만든다. 주소 유효시간을 T, 재사용 시간을 R이라 하면
 * 호출한 쪽이 받는 주소는 항상 (T - R) 이상 남아 있다. 서버 안(메모리)에만 두므로 재시작하면 비워지고,
 * 서버가 여러 대면 대마다 따로 가진다(동작은 같고 적중률만 낮아진다).
 *
 * <p>권한 확인은 호출하는 쪽에서 끝낸 뒤 이 클래스를 부른다. 이 클래스는 키만 보고 주소를 돌려준다.
 */
final class PresignedUrlCache {

    private record Entry(String url, Instant createdAt) {
    }

    private final Duration reuse;
    private final int maxEntries;
    private final Clock clock;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    /**
     * @param reuse      한 번 만든 주소를 다시 쓰는 시간. 0이면 재사용하지 않는다.
     * @param maxEntries 저장할 최대 개수. 넘기면 만료된 것부터, 그래도 넘으면 가장 오래된 것부터 지운다.
     *                   동시에 여러 요청이 들어오면 잠깐 이 값을 넘을 수 있다.
     */
    PresignedUrlCache(Duration reuse, int maxEntries, Clock clock) {
        if (reuse.isNegative()) {
            throw new IllegalArgumentException("재사용 시간은 0 이상이어야 합니다: " + reuse);
        }
        if (maxEntries < 1) {
            throw new IllegalArgumentException("최대 저장 개수는 1 이상이어야 합니다: " + maxEntries);
        }
        this.reuse = reuse;
        this.maxEntries = maxEntries;
        this.clock = clock;
    }

    /** 재사용할 수 있는 주소가 있으면 그것을, 없으면 {@code signer}로 새로 만들어 저장하고 돌려준다. */
    String get(String key, Supplier<String> signer) {
        if (reuse.isZero()) {
            return signer.get();
        }
        Instant now = clock.instant();
        Entry hit = entries.get(key);
        if (hit != null && isFresh(hit, now)) {
            return hit.url();
        }
        if (hit == null && entries.size() >= maxEntries) {
            makeRoom(now);
        }
        // 같은 키를 동시에 요청해도 서명은 한 번만 한다. 서명이 실패하면 아무것도 저장되지 않는다.
        return entries.compute(key, (k, current) ->
                current != null && isFresh(current, now) ? current : new Entry(signer.get(), now)).url();
    }

    int size() {
        return entries.size();
    }

    private boolean isFresh(Entry entry, Instant now) {
        return now.isBefore(entry.createdAt().plus(reuse));
    }

    private synchronized void makeRoom(Instant now) {
        entries.values().removeIf(entry -> !isFresh(entry, now));
        if (entries.size() < maxEntries) {
            return;
        }
        entries.entrySet().stream()
                .min(Map.Entry.comparingByValue(Comparator.comparing(Entry::createdAt)))
                .ifPresent(oldest -> entries.remove(oldest.getKey(), oldest.getValue()));
    }
}
