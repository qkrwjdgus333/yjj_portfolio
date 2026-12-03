package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDateTime;

import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// A6 응답
public record ApproveReservationResponse(Long id, ReservationStatus status, LocalDateTime processedAt) {

    public static ApproveReservationResponse from(Reservation reservation) {
        return new ApproveReservationResponse(reservation.getId(), reservation.getStatus(), reservation.getProcessedAt());
    }
}
