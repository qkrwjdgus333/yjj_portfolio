package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRejected;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;

// 휴일 자동 거절 한 건 = 트랜잭션 하나. ReservationHolidayRejectService가 같은 클래스 안에서 부르면 @Transactional이 안 걸려서 따로 둔다
@Component
@RequiredArgsConstructor
class ReservationHolidayRejectTransaction {

    private final ReservationRepository reservationRepository;
    private final ApplicationEventPublisher eventPublisher;

    // 예약 행을 잠그고 다시 읽은 뒤, 아직 승인 대기·승인 완료이고 끝나지 않았을 때만 거절한다 (그사이 관리자가 처리했거나 신청자가 취소했으면 건너뜀)
    // 다른 예약과의 겹침을 보지 않으므로 회의실은 잠그지 않는다. 메일은 커밋 뒤 ReservationRejected로 나간다
    // 승인 완료였으면 "확정된 예약이 취소되었습니다", 승인 대기였으면 "예약이 거절되었습니다"
    @Transactional
    public boolean reject(Long id, LocalDateTime now) {
        return reservationRepository.findByIdForUpdate(id)
                .filter(reservation -> reservation.isHolidayRejectable(now))
                .map(reservation -> {
                    ReservationStatus before = reservation.getStatus();
                    reservation.rejectForHoliday(now);
                    eventPublisher.publishEvent(
                            new ReservationRejected(reservation.getId(), before == ReservationStatus.APPROVED));
                    ReservationStatusLog.afterCommit(reservation.getId(), before, reservation.getStatus(),
                            ReservationStatusLog.SYSTEM);
                    return true;
                })
                .orElse(false);
    }
}
