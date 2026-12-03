package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.admin.domain.Admin;
import com.hkcmc.yeonjije_reservation.admin.domain.AdminRepository;
import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationApproved;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;
import com.hkcmc.yeonjije_reservation.room.domain.MeetingRoom;
import com.hkcmc.yeonjije_reservation.room.domain.MeetingRoomRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReservationApproveService {

    private final ReservationRepository reservationRepository;
    private final MeetingRoomRepository meetingRoomRepository;
    private final AdminRepository adminRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    // A6. 검사 순서: 없음(404) → 승인 대기 아님(409 ALREADY_PROCESSED) → 끝남(409 RESERVATION_EXPIRED)
    //     → 승인 완료와 겹침(409 TIME_SLOT_CONFLICT). 잠금 대기 3초 초과는 409 CONCURRENT_REQUEST
    // 조회 순서가 중요하다: MySQL(REPEATABLE READ)은 첫 일반 SELECT 때 읽는 시점이 고정된다.
    // 잠금 전에 일반 조회를 하면 잠금을 받은 뒤에도 방금 승인된 예약이 안 보여 이중 승인이 생긴다.
    // 그래서 예약 행 잠금 → 회의실 행 잠금 → (여기서부터 일반 조회) 같은 날 승인 완료 예약 순서로 읽는다
    @Transactional
    public ApproveReservationResponse approve(Long id, Long adminId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND_FOR_ADMIN));
        MeetingRoom room = meetingRoomRepository.findByIdForUpdate(reservation.getRoom().getId())
                .orElseThrow();

        Admin admin = adminRepository.findByIdAndDeletedAtIsNull(adminId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        List<Reservation> approvedSameDay = reservationRepository.findAllByRoomAndReservationDateAndStatus(
                room, reservation.getReservationDate(), ReservationStatus.APPROVED);

        ReservationStatus from = reservation.getStatus();
        reservation.approve(admin, approvedSameDay, LocalDateTime.now(clock));
        eventPublisher.publishEvent(new ReservationApproved(reservation.getId()));
        ReservationStatusLog.afterCommit(reservation.getId(), from, reservation.getStatus(), ReservationStatusLog.admin(adminId));
        return ApproveReservationResponse.from(reservation);
    }
}
