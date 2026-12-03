package com.hkcmc.yeonjije_reservation.global.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentMap;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;

// 키(IP)마다 정해진 시간 창 안에서 요청 수를 센다. 서버 메모리에만 둔다 (서버 1대 기준)
// 저장소는 Caffeine 캐시 (점검: IP를 바꿔 가며 오는 요청에 메모리가 끝없이 늘지 않게)
// - 마지막 요청 뒤 창 시간이 지나면 저절로 지운다 (창이 끝난 기록은 어차피 다시 1부터 센다)
// - 키가 최대 개수를 넘으면 덜 쓰인 것부터 지운다. 지워진 IP는 처음부터 다시 세지만, 메모리·CPU가 버티는 게 먼저다
public class FixedWindowRateLimiter {

    // 기록 하나는 100바이트 남짓이라 10만 개여도 십몇 MB 정도
    static final long MAX_KEYS = 100_000;

    private final int maxRequests;
    private final Duration window;
    private final Clock clock;
    private final Cache<String, Window> cache;
    private final ConcurrentMap<String, Window> windows;

    public FixedWindowRateLimiter(int maxRequests, Duration window, Clock clock) {
        this(maxRequests, window, clock, MAX_KEYS, Ticker.systemTicker());
    }

    // 테스트에서 키 상한과 캐시 시계(만료 판단용)를 바꿔 넣는다
    FixedWindowRateLimiter(int maxRequests, Duration window, Clock clock, long maxKeys, Ticker ticker) {
        this.maxRequests = maxRequests;
        this.window = window;
        this.clock = clock;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(window)
                .maximumSize(maxKeys)
                .ticker(ticker)
                .build();
        this.windows = cache.asMap();
    }

    // 허용이면 0, 초과면 다시 시도할 수 있을 때까지 남은 초 (Retry-After)
    public long tryAcquire(String key) {
        return tryAcquire(key, maxRequests);
    }

    // 키마다 한도가 다를 때 (회사 IP는 크게, IpRateLimiter)
    // 창이 끝났는지는 캐시 만료가 아니라 Clock으로 판단한다 (만료는 메모리 정리용이라 조금 늦게 지워질 수 있음)
    public long tryAcquire(String key, int maxRequests) {
        Instant now = clock.instant();
        Window current = windows.compute(key, (k, old) -> (old == null || old.hasEnded(now))
                ? new Window(now.plus(window), 1)
                : new Window(old.endsAt(), old.count() + 1));

        long retryAfterSeconds = 0;
        if (current.count() > maxRequests) {
            // 1초 미만이 남아도 0이 아니라 1초로 알려준다
            retryAfterSeconds = Math.max(1, Duration.between(now, current.endsAt()).toSeconds());
        }
        return retryAfterSeconds;
    }

    // 지금 들고 있는 키 개수 (테스트용, 정리를 먼저 끝낸 뒤 센다)
    long size() {
        cache.cleanUp();
        return cache.estimatedSize();
    }

    private record Window(Instant endsAt, int count) {

        boolean hasEnded(Instant now) {
            return !now.isBefore(endsAt);
        }
    }
}
