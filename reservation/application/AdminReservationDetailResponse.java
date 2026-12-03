package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import com.hkcmc.yeonjije_reservation.admin.domain.Admin;
import com.hkcmc.yeonjije_reservation.reservation.domain.Applicant;
import com.hkcmc.yeonjije_reservation.reservation.domain.ConflictType;
import com.hkcmc.yeonjije_reservation.reservation.domain.RejectReason;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationSlots;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// A5 응답 (관리자 화면 A3 상세). 관리자는 연락처·이메일까지 본다
// info_public: 승인하면 U7에서 다른 이용자에게 사유·신청자가 보이는지 관리자가 알 수 있게
public record AdminReservationDetailResponse(
        Long id,
        String reservationCode,
        ReservationStatus status,
        LocalDate date,
        List<String> slots,
        List<String> timeRanges,
        ApplicantDetail applicant,
        String purpose,
        boolean infoPublic,
        LocalDateTime createdAt,
        LocalDateTime processedAt,
        String processedBy,
        LocalDateTime canceledAt,
        RejectReason rejectReasonCode,
        String rejectReason,
        ConflictType conflictType,
        boolean approvable,
        boolean rejectable,
        List<Conflict> conflicts) {

    static final String AUTO_PROCESSED = "자동 처리";

    // 겹침 안내 순서: 승인 완료 먼저, 그다음 신청 순 (예약번호 = 신청일 + 그날 순번이라 신청 순과 같다)
    private static final Comparator<Reservation> CONFLICT_ORDER = Comparator
            .comparing((Reservation other) -> other.getStatus() != ReservationStatus.APPROVED)
            .thenComparing(Reservation::getReservationCode);

    // sameDayReservations: 같은 회의실·날짜의 승인 대기·승인 완료 예약 (승인 대기가 아니면 빈 목록이어도 된다)
    public static AdminReservationDetailResponse of(Reservation reservation, List<Reservation> sameDayReservations,
            LocalDateTime now) {
        ReservationSlots slots = reservation.getTime().slots();
        Applicant applicant = reservation.getApplicant();
        boolean pending = reservation.getStatus() == ReservationStatus.PENDING;

        ConflictType conflictType = null;
        List<Conflict> conflicts = List.of();
        if (pending) {
            conflictType = reservation.conflictType(sameDayReservations);
            conflicts = reservation.conflictsAmong(sameDayReservations).stream()
                    .sorted(CONFLICT_ORDER)
                    .map(other -> Conflict.of(reservation, other))
                    .toList();
        }

        return new AdminReservationDetailResponse(
                reservation.getId(),
                reservation.getReservationCode(),
                reservation.getStatus(),
                reservation.getReservationDate(),
                slots.toStrings(),
                slots.toRanges(),
                ApplicantDetail.from(applicant),
                reservation.getPurpose(),
                reservation.isInfoPublic(),
                reservation.getCreatedAt(),
                reservation.getProcessedAt(),
                processedByName(reservation),
                reservation.getCanceledAt(),
                reservation.getRejectReasonCode(),
                reservation.getRejectReason(),
                conflictType,
                reservation.isApprovable(sameDayReservations, now),
                reservation.isRejectable(now),
                conflicts);
    }

    // 처리한 관리자 이름. 자동 거절(EXPIRED·HOLIDAY)은 처리자 없이 저장되므로 "자동 처리"로 보여준다
    private static String processedByName(Reservation reservation) {
        Admin processedBy = reservation.getProcessedBy();
        String name = null;
        RejectReason reason = reservation.getRejectReasonCode();
        if (reason != null && reason.isAutomatic()) {
            name = AUTO_PROCESSED;
        } else if (processedBy != null) {
            name = processedBy.getName();
        }
        return name;
    }

    // phone은 숫자만 (하이픈은 프론트에서)
    public record ApplicantDetail(String name, String organization, String position, String phone, String email) {

        static ApplicantDetail from(Applicant applicant) {
            return new ApplicantDetail(applicant.getName(), applicant.getOrganization(), applicant.getPosition(),
                    applicant.getPhone(), applicant.getEmail());
        }
    }

    // 겹침 안내 박스 한 줄: "승인 불가 · 오수현 님 14:00~16:00 승인됨"
    public record Conflict(Long id, ReservationStatus status, String applicantName, List<String> timeRanges,
            List<String> overlappingSlots) {

        static Conflict of(Reservation reservation, Reservation other) {
            return new Conflict(
                    other.getId(),
                    other.getStatus(),
                    other.getApplicant().getName(),
                    other.getTime().slots().toRanges(),
                    ReservationSlots.of(reservation.overlappingSlots(other)).toStrings());
        }
    }
}
