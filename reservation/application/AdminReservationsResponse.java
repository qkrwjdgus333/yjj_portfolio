package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.hkcmc.yeonjije_reservation.reservation.application.ReservationAppliedResponse.ApplicantSummary;
import com.hkcmc.yeonjije_reservation.reservation.domain.Applicant;
import com.hkcmc.yeonjije_reservation.reservation.domain.ConflictType;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationSlots;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// A4 응답 (관리자 화면 A2 목록). 목록에는 연락처·이메일을 넣지 않는다 (상세 A5에서 본다)
public record AdminReservationsResponse(
        ReservationStatus status,
        long pendingCount,
        int page,
        int size,
        boolean hasNext,
        List<AdminReservation> reservations) {

    // 화면 열: 일시, 신청자, 소속, 예약 목적, 신청 시각, 상태(conflict_type, 승인 대기 탭만)
    public record AdminReservation(
            Long id,
            String reservationCode,
            ReservationStatus status,
            LocalDate date,
            List<String> slots,
            List<String> timeRanges,
            ApplicantSummary applicant,
            String purpose,
            LocalDateTime createdAt,
            ConflictType conflictType) {

        static AdminReservation of(Reservation reservation, ConflictType conflictType) {
            ReservationSlots slots = reservation.getTime().slots();
            Applicant applicant = reservation.getApplicant();
            return new AdminReservation(
                    reservation.getId(),
                    reservation.getReservationCode(),
                    reservation.getStatus(),
                    reservation.getReservationDate(),
                    slots.toStrings(),
                    slots.toRanges(),
                    new ApplicantSummary(applicant.getName(), applicant.getOrganization(), applicant.getPosition()),
                    reservation.getPurpose(),
                    reservation.getCreatedAt(),
                    conflictType);
        }
    }
}
