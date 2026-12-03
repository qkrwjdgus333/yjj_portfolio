package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.hkcmc.yeonjije_reservation.reservation.application.ReservationAppliedResponse.ApplicantSummary;
import com.hkcmc.yeonjije_reservation.reservation.domain.Applicant;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationSlots;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// U5 응답 (예약번호 입력 후 상세 조회 화면). 연락처·이메일은 화면에 없어서 내려주지 않는다
public record ReservationDetailResponse(
        Long id,
        String reservationCode,
        ReservationStatus status,
        LocalDate date,
        List<String> slots,
        List<String> timeRanges,
        String title,
        ApplicantSummary applicant,
        String rejectReason,
        boolean cancelable,
        LocalDateTime createdAt) {

    public static ReservationDetailResponse of(Reservation reservation, LocalDateTime now) {
        ReservationSlots slots = reservation.getTime().slots();
        Applicant applicant = reservation.getApplicant();
        return new ReservationDetailResponse(
                reservation.getId(),
                reservation.getReservationCode(),
                reservation.getStatus(),
                reservation.getReservationDate(),
                slots.toStrings(),
                slots.toRanges(),
                reservation.getPurpose(),
                new ApplicantSummary(applicant.getName(), applicant.getOrganization(), applicant.getPosition()),
                reservation.getRejectReason(),
                reservation.isCancelable(now),
                reservation.getCreatedAt());
    }
}
