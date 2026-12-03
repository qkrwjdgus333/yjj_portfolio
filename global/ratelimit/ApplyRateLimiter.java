package com.hkcmc.yeonjije_reservation.global.ratelimit;

import java.time.Clock;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.global.error.TooManyRequestsException;

import lombok.extern.slf4j.Slf4j;

// 신청(U3) IP 요청 제한. 다른 API처럼 인터셉터로 걸지 않고 신청 서비스가 직접 부른다
// 같은 Idempotency-Key로 이미 저장된 예약을 돌려주는 재요청(네트워크 재시도)은 세지 않으려고, 그 확인 뒤에 불러야 해서
// 세 가지를 차례로 본다: 연달아 보내기(1초 1건) → 10분 한도 → 하루 한도
// 앞에서 막힌 요청은 뒤 한도에 세지 않는다 (두 번 누른 신청이 하루 한도를 깎지 않게)
@Slf4j
@Component
public class ApplyRateLimiter {

    private final IpRateLimiter burstLimiter;
    private final IpRateLimiter limiter;
    private final IpRateLimiter dailyLimiter;

    // 회사 IP 목록이 틀리면 여기서 서버 시작이 멈춘다
    public ApplyRateLimiter(RateLimitProperties properties, ObjectProvider<Clock> clock) {
        Clock now = clock.getIfAvailable(Clock::systemUTC);
        CompanyIpRanges companyIps = properties.companyIpRanges();
        // 연달아 보내기는 회사 IP도 같은 한도 (배수 1)
        this.burstLimiter = new IpRateLimiter(properties.applyBurstMaxRequests(), properties.applyBurstWindow(),
                companyIps, 1, now);
        this.limiter = new IpRateLimiter(properties.applyMaxRequests(), properties.applyWindow(),
                companyIps, properties.companyMultiplier(), now);
        this.dailyLimiter = IpRateLimiter.withCompanyMax(properties.applyDailyMaxRequests(),
                properties.applyDailyCompanyMaxRequests(), properties.applyDailyWindow(), companyIps, now);
    }

    // 한도를 넘으면 429 (Retry-After 포함). 어느 한도인지는 에러 코드·문구로 알린다
    public void check(String clientIp) {
        long retryAfterSeconds = burstLimiter.tryAcquire(clientIp);
        if (retryAfterSeconds > 0) {
            throw reject(ErrorCode.APPLY_TOO_FAST, clientIp, retryAfterSeconds);
        }
        retryAfterSeconds = limiter.tryAcquire(clientIp);
        if (retryAfterSeconds > 0) {
            throw reject(ErrorCode.TOO_MANY_REQUESTS, clientIp, retryAfterSeconds);
        }
        retryAfterSeconds = dailyLimiter.tryAcquire(clientIp);
        if (retryAfterSeconds > 0) {
            throw reject(ErrorCode.APPLY_DAILY_LIMIT, clientIp, retryAfterSeconds);
        }
    }

    private static TooManyRequestsException reject(ErrorCode errorCode, String clientIp, long retryAfterSeconds) {
        log.warn("신청 요청 제한: {}, ip={}, retry_after={}s", errorCode.name(), clientIp, retryAfterSeconds);
        return new TooManyRequestsException(errorCode, retryAfterSeconds);
    }
}
