package com.hkcmc.yeonjije_reservation.global.ratelimit;

import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import com.hkcmc.yeonjije_reservation.global.error.TooManyRequestsException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 필터가 아니라 인터셉터인 이유: 여기서 던진 예외는 GlobalExceptionHandler가 공통 에러 형식으로 바꿔 준다
public class RateLimitInterceptor implements HandlerInterceptor {

    private final IpRateLimiter rateLimiter;

    public RateLimitInterceptor(IpRateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    // 프록시 뒤에 배포하면 실제 IP를 받도록 server.forward-headers-strategy 설정이 필요하다
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 사전 요청(OPTIONS)은 실제 조회가 아니므로 세지 않는다
        if (!CorsUtils.isPreFlightRequest(request)) {
            long retryAfterSeconds = rateLimiter.tryAcquire(request.getRemoteAddr());
            if (retryAfterSeconds > 0) {
                throw new TooManyRequestsException(retryAfterSeconds);
            }
        }
        return true;
    }
}
