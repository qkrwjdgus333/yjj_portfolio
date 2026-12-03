package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDateTime;

import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// U6 응답 (화면: "예약이 취소되었습니다.")
public record CancelReservationResponse(Long id, ReservationStatus status, LocalDateTime canceledAt) {

    public static CancelReservationResponse from(Reservation reservation) {
        return new CancelReservationResponse(reservation.getId(), reservation.getStatus(), reservation.getCanceledAt());
    }
}
