package com.hkcmc.yeonjije_reservation.admin.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Caffeine;

// 같은 아이디로 5번 연속 실패하면 10분 잠금. 성공하면 초기화. 서버 메모리에만 둔다 (서버 1대 기준)
// 저장소는 Caffeine 캐시: 마지막 실패 뒤 10분이 지나면 지우고, 아이디 수에 상한을 둔다
// (없는 아이디를 바꿔 가며 보내도 메모리가 끝없이 늘지 않게. 실패 기록도 10분 뒤 사라지므로 "10분 안에 5번" 기준이 된다)
@Component
public class LoginAttemptLimiter {

    static final int MAX_FAILURES = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(10);
    private static final long MAX_LOGIN_IDS = 100_000;

    private final Clock clock;
    private final ConcurrentMap<String, Attempts> attempts = Caffeine.newBuilder()
            .expireAfterWrite(LOCK_DURATION)
            .maximumSize(MAX_LOGIN_IDS)
            .<String, Attempts>build()
            .asMap();

    public LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    // 잠겨 있으면 풀릴 때까지 남은 초 (Retry-After), 아니면 0
    public long lockedSeconds(String loginId) {
        Instant now = clock.instant();
        Attempts current = attempts.get(key(loginId));
        long seconds = 0;
        if (current != null && current.isLocked(now)) {
            seconds = Math.max(1, Duration.between(now, current.lockedUntil()).toSeconds());
        }
        return seconds;
    }

    // 실패 1회 기록. 5번째 실패부터 10분 잠금 (잠금이 끝났으면 처음부터 다시 센다)
    public void recordFailure(String loginId) {
        Instant now = clock.instant();
        attempts.compute(key(loginId), (k, old) -> {
            int failures = (old == null || old.lockExpired(now)) ? 1 : old.failures() + 1;
            Instant lockedUntil = (failures >= MAX_FAILURES) ? now.plus(LOCK_DURATION) : null;
            return new Attempts(failures, lockedUntil);
        });
    }

    public void reset(String loginId) {
        attempts.remove(key(loginId));
    }

    // 잠금에서 같은 아이디로 세는지. 로그인은 DB가 찾아 준 아이디가 이 기준으로도 같을 때만 그 관리자로 본다
    public static boolean sameLoginId(String a, String b) {
        return key(a).equals(key(b));
    }

    // 대소문자만 다른 아이디는 같은 아이디로 센다 (DB 비교가 대소문자를 구분하지 않으므로)
    private static String key(String loginId) {
        return loginId.trim().toLowerCase(Locale.ROOT);
    }

    private record Attempts(int failures, Instant lockedUntil) {

        boolean isLocked(Instant now) {
            return lockedUntil != null && now.isBefore(lockedUntil);
        }

        boolean lockExpired(Instant now) {
            return lockedUntil != null && !now.isBefore(lockedUntil);
        }
    }
}
