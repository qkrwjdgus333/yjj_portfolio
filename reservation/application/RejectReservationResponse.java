package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDateTime;

import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// A7 응답. reject_reason은 신청자에게 전달되는 문구 (직접 입력이면 관리자가 쓴 내용)
public record RejectReservationResponse(Long id, ReservationStatus status, LocalDateTime processedAt,
        String rejectReason) {

    public static RejectReservationResponse from(Reservation reservation) {
        return new RejectReservationResponse(reservation.getId(), reservation.getStatus(), reservation.getProcessedAt(),
                reservation.getRejectReason());
    }
}
