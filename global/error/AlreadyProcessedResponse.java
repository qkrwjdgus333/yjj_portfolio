package com.hkcmc.yeonjije_reservation.global.error;

import java.time.LocalDateTime;

// 에러 응답 공통 형식 + current_status, processed_at (명세 A6)
public record AlreadyProcessedResponse(int status, String code, String message, String currentStatus, LocalDateTime processedAt) {

    public static AlreadyProcessedResponse of(AlreadyProcessedException e) {
        ErrorCode errorCode = e.getErrorCode();
        return new AlreadyProcessedResponse(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage(),
                e.getCurrentStatus(), e.getProcessedAt());
    }
}
