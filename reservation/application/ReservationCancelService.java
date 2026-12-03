package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.reservation.domain.PhoneNumber;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReservationCancelService {

    private final ReservationRepository reservationRepository;
    private final Clock clock;

    // U6. 검사 순서: 본인 확인(404, U5와 같은 기준) → 취소 가능 여부(409 NOT_CANCELABLE)
    // 예약 행을 잠근 채로 확인하고 바꾸므로, 동시에 들어온 취소·승인 중 먼저 온 하나만 성공한다
    @Transactional
    public CancelReservationResponse cancel(Long id, String name, String phone, String reservationCode) {
        PhoneNumber phoneNumber = PhoneNumber.of(phone);
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .filter(found -> found.isOwnedBy(name, phoneNumber, reservationCode))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

        ReservationStatus from = reservation.getStatus();
        reservation.cancel(LocalDateTime.now(clock));
        ReservationStatusLog.afterCommit(reservation.getId(), from, reservation.getStatus(), ReservationStatusLog.APPLICANT);
        return CancelReservationResponse.from(reservation);
    }
}
