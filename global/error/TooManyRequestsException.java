package com.hkcmc.yeonjije_reservation.global.error;

import lombok.Getter;

// 429 (요청 과다 TOO_MANY_REQUESTS, 로그인 잠금 LOGIN_LOCKED). 응답 헤더 Retry-After(초)를 함께 보낸다
@Getter
public class TooManyRequestsException extends BusinessException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(long retryAfterSeconds) {
        this(ErrorCode.TOO_MANY_REQUESTS, retryAfterSeconds);
    }

    public TooManyRequestsException(ErrorCode errorCode, long retryAfterSeconds) {
        super(errorCode);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
