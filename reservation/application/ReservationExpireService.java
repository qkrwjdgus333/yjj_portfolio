package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 끝날 때까지 처리되지 않은 승인 대기를 사유 EXPIRED로 거절한다 (명세 1-11). 스케줄러가 매시 1분·31분에 부른다
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationExpireService {

    private final ReservationRepository reservationRepository;
    private final ReservationExpireTransaction expireTransaction;
    private final Clock clock;

    // 거절한 건수를 돌려준다. 한 건이 실패해도(잠금 대기 초과, 슬롯이 깨진 행 등) 나머지는 계속하고, 실패한 건은 다음 실행에서 다시 대상이 된다
    // 끝났는지 판단(isExpirable)도 건별 처리 안에서 한다: 슬롯이 깨진 행 하나가 실행 전체를 멈추지 않게
    public int expireEnded() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Reservation> candidates = reservationRepository
                .findAllByStatusAndReservationDateLessThanEqual(ReservationStatus.PENDING, now.toLocalDate());

        int ended = 0;
        int expired = 0;
        for (Reservation candidate : candidates) {
            try {
                if (candidate.isExpirable(now)) {
                    ended++;
                    if (expireTransaction.expire(candidate.getId(), now)) {
                        expired++;
                    }
                }
            } catch (DataIntegrityViolationException e) {
                // 다시 해도 계속 실패하는 경우라 WARN으로 두면 자동 거절이 조용히 멈춘다. 예전 DB의 CHECK 제약이 EXPIRED를 막는 경우가 대표적
                // 오류 문구는 남기지 않는다 (SQL·값이 섞일 수 있음)
                log.error("자동 거절 실패 - DB 제약 위반, README 'DB 정리' 확인 필요: reservationId={}, error={}",
                        candidate.getId(), e.getClass().getName());
            } catch (RuntimeException e) {
                log.warn("자동 거절 실패 (다음 실행에서 다시 시도): reservationId={}, error={}", candidate.getId(), e.toString());
            }
        }
        if (ended > 0) {
            log.info("끝난 승인 대기 자동 거절: 대상 {}건, 거절 {}건", ended, expired);
        }
        return expired;
    }
}
