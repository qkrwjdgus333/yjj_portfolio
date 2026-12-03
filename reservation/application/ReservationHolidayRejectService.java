package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.hkcmc.yeonjije_reservation.calendar.domain.ReservableDatePolicy;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 예약을 받은 뒤 공휴일·휴관일이 된 날의 승인 대기·승인 완료를 사유 HOLIDAY로 거절한다 (명세 1-13)
// 공휴일 동기화 바로 뒤(매일 04:00, 서버 시작 때)에 부른다. 휴일에는 담당자도 쉬므로 관리자 손을 거치지 않고 신청자에게 바로 알린다
// 승인 대기도 같이 거절한다: 남겨 두면 실수로 승인했다가 다음 동기화 때 다시 취소되어 신청자가 확정·취소 메일을 연달아 받는다
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationHolidayRejectService {

    private static final List<ReservationStatus> TARGET_STATUSES =
            List.of(ReservationStatus.PENDING, ReservationStatus.APPROVED);

    private final ReservableDatePolicy reservableDatePolicy;
    private final ReservationRepository reservationRepository;
    private final ReservationHolidayRejectTransaction rejectTransaction;
    private final Clock clock;

    // 거절한 건수를 돌려준다. 한 건이 실패해도 나머지는 계속하고, 실패한 건은 다음 실행에서 다시 대상이 된다
    public int rejectOnHolidays() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<LocalDate> holidays = reservableDatePolicy.holidaysAhead();
        if (holidays.isEmpty()) {
            return 0;
        }
        List<Reservation> candidates = reservationRepository.findAllByReservationDateInAndStatusIn(holidays,
                TARGET_STATUSES);

        int targets = 0;
        int rejected = 0;
        for (Reservation candidate : candidates) {
            try {
                if (candidate.isHolidayRejectable(now)) {
                    targets++;
                    if (rejectTransaction.reject(candidate.getId(), now)) {
                        rejected++;
                        // 되돌릴 수 없는 처리라 어느 날짜 때문에 거절했는지 남긴다 (공휴일 API가 날짜를 잘못 보냈을 때 확인용)
                        log.info("휴일 자동 거절: reservationId={}, date={}", candidate.getId(),
                                candidate.getReservationDate());
                    }
                }
            } catch (RuntimeException e) {
                log.warn("휴일 자동 거절 실패 (다음 실행에서 다시 시도): reservationId={}, error={}", candidate.getId(),
                        e.getClass().getName());
            }
        }
        if (targets > 0) {
            log.info("공휴일·휴관일이 된 날의 예약 자동 거절: 대상 {}건, 거절 {}건", targets, rejected);
        }
        return rejected;
    }
}
