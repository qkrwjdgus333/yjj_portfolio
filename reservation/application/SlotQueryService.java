package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.calendar.domain.ReservableDatePolicy;
import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.reservation.domain.DailySlots;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SlotQueryService {

    private final ReservableDatePolicy reservableDatePolicy;
    private final ReservationRepository reservationRepository;
    private final Clock clock;

    public SlotsResponse getSlots(LocalDate date) {
        boolean reservableDate = reservableDatePolicy.isReservable(date);
        // 회색 슬롯은 승인 완료만 (명세 6장 #3, U1 초록 점과 같은 기준)
        List<LocalTime> reserved = reservationRepository.findSlotStartTimes(date, ReservationStatus.APPROVED);

        return SlotsResponse.of(date, reservableDate,
                DailySlots.evaluate(date, reservableDate, reserved, LocalDateTime.now(clock)));
    }

    // U7. 그 슬롯을 차지한 승인 완료 예약 (U2 회색 슬롯과 같은 기준). 없으면 404
    // 슬롯 시각이 아닌 값(09:15), 예약 불가일, 그사이 취소된 예약은 모두 "없음"으로 같게 응답한다
    // 지난 날짜도 보여준다: 이름·소속은 신청 때 공개를 고른 예약만 나가고, 비공개면 서버에서 비운다 (SlotReservationResponse)
    public SlotReservationResponse getSlotReservation(LocalDate date, LocalTime startTime) {
        Long id = reservationRepository.findIdsBySlot(date, startTime, ReservationStatus.APPROVED).stream()
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.SLOT_RESERVATION_NOT_FOUND));
        return reservationRepository.findWithSlotsById(id)
                .map(SlotReservationResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.SLOT_RESERVATION_NOT_FOUND));
    }
}
