package com.hkcmc.yeonjije_reservation.global.ratelimit;

import java.time.Clock;
import java.time.Duration;

// IP마다 요청 수를 센다. 회사 IP는 한도에 배수를 곱해 크게 쓴다 (사무실 전체가 IP 하나로 나가므로)
// 회사 IP라도 아예 빼지는 않는다: 사내 PC 하나가 잘못 돌아도 끝없이 들어오지 않게
public class IpRateLimiter {

    private final FixedWindowRateLimiter windows;
    private final int maxRequests;
    private final int companyMaxRequests;
    private final CompanyIpRanges companyIps;

    public IpRateLimiter(int maxRequests, Duration window, CompanyIpRanges companyIps, int companyMultiplier, Clock clock) {
        this(maxRequests, Math.multiplyExact(maxRequests, companyMultiplier), window, companyIps, clock);
    }

    private IpRateLimiter(int maxRequests, int companyMaxRequests, Duration window, CompanyIpRanges companyIps, Clock clock) {
        this.windows = new FixedWindowRateLimiter(maxRequests, window, clock);
        this.maxRequests = maxRequests;
        this.companyMaxRequests = companyMaxRequests;
        this.companyIps = companyIps;
    }

    // 회사 IP 한도를 배수가 아니라 값으로 따로 줄 때 (신청 하루 한도)
    public static IpRateLimiter withCompanyMax(int maxRequests, int companyMaxRequests, Duration window,
            CompanyIpRanges companyIps, Clock clock) {
        return new IpRateLimiter(maxRequests, companyMaxRequests, window, companyIps, clock);
    }

    // 허용이면 0, 초과면 다시 시도할 수 있을 때까지 남은 초 (Retry-After)
    // IPv6는 /64로 묶어 센다 (ClientIpKey). 회사 IP인지는 주소 그대로 본다
    public long tryAcquire(String ip) {
        return windows.tryAcquire(ClientIpKey.of(ip), companyIps.contains(ip) ? companyMaxRequests : maxRequests);
    }
}
