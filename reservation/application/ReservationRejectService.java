package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.admin.domain.Admin;
import com.hkcmc.yeonjije_reservation.admin.domain.AdminRepository;
import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.reservation.domain.RejectReason;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRejected;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReservationRejectService {

    private final ReservationRepository reservationRepository;
    private final AdminRepository adminRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    // A7. 검사 순서: 삭제된 관리자(401) → 없음(404) → 거절·취소된 예약(409 ALREADY_PROCESSED) → 끝난 승인 완료(409 RESERVATION_EXPIRED)
    // 승인 대기는 시작·끝이 지나도, 승인 완료는 끝나기 전까지 거절할 수 있다 (Reservation.reject)
    // 거절은 다른 예약과의 겹침을 보지 않으므로 회의실은 잠그지 않고 예약 행만 잠근다 (동시에 온 승인·거절·취소 중 하나만 성공)
    // 승인(A6)과 달리 잠금 뒤에 다시 읽는 다른 예약이 없어서, 관리자를 먼저 일반 조회해도 옛 시점 문제가 없다
    @Transactional
    public RejectReservationResponse reject(Long id, Long adminId, RejectReason reason, String detail) {
        Admin admin = adminRepository.findByIdAndDeletedAtIsNull(adminId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND_FOR_ADMIN));

        ReservationStatus from = reservation.getStatus();
        boolean wasApproved = from == ReservationStatus.APPROVED;
        reservation.reject(admin, reason, detail, LocalDateTime.now(clock));
        eventPublisher.publishEvent(new ReservationRejected(reservation.getId(), wasApproved));
        ReservationStatusLog.afterCommit(reservation.getId(), from, reservation.getStatus(), ReservationStatusLog.admin(adminId));
        return RejectReservationResponse.from(reservation);
    }
}
