package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.hkcmc.yeonjije_reservation.reservation.domain.Applicant;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationSlots;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// U3 201 응답 (예약완료 화면). 같은 Idempotency-Key로 다시 요청해도 같은 내용이 나간다
public record ReservationAppliedResponse(
        Long id,
        String reservationCode,
        ReservationStatus status,
        LocalDate date,
        List<String> slots,
        List<String> timeRanges,
        ApplicantSummary applicant,
        LocalDateTime createdAt) {

    public static ReservationAppliedResponse from(Reservation reservation) {
        ReservationSlots slots = reservation.getTime().slots();
        Applicant applicant = reservation.getApplicant();
        return new ReservationAppliedResponse(
                reservation.getId(),
                reservation.getReservationCode(),
                reservation.getStatus(),
                reservation.getReservationDate(),
                slots.toStrings(),
                slots.toRanges(),
                new ApplicantSummary(applicant.getName(), applicant.getOrganization(), applicant.getPosition()),
                reservation.getCreatedAt());
    }

    // 완료 화면 "이름 / 소속 직책"에 쓰는 것만 (연락처·이메일은 내려주지 않는다)
    public record ApplicantSummary(String name, String organization, String position) {
    }
}
