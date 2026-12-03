package com.hkcmc.yeonjije_reservation.global.error;

import java.time.LocalDateTime;

import lombok.Getter;

// 409 ALREADY_PROCESSED. 화면 A5 "11월 6일 11:02 승인 완료"를 그릴 수 있게 현재 상태와 처리 시각을 함께 담는다
@Getter
public class AlreadyProcessedException extends BusinessException {

    private final String currentStatus;
    private final LocalDateTime processedAt;

    public AlreadyProcessedException(String currentStatus, LocalDateTime processedAt) {
        super(ErrorCode.ALREADY_PROCESSED);
        this.currentStatus = currentStatus;
        this.processedAt = processedAt;
    }
}
