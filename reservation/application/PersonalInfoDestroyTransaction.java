package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationPersonalInfoDestroyed;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;

import lombok.RequiredArgsConstructor;

// 개인정보 파기 한 건 = 트랜잭션 하나. PersonalInfoDestroyService가 같은 클래스 안에서 부르면 @Transactional이 안 걸려서 따로 둔다
@Component
@RequiredArgsConstructor
class PersonalInfoDestroyTransaction {

    private final ReservationRepository reservationRepository;
    private final ApplicationEventPublisher eventPublisher;

    // 예약 행을 잠그고 다시 읽은 뒤, 아직 대상일 때만 파기한다
    // 알림 기록의 신청자 이메일은 이벤트를 받은 쪽이 같은 트랜잭션에서 지운다 (하나라도 실패하면 둘 다 되돌린다)
    @Transactional
    public boolean destroy(Long id, LocalDateTime now) {
        return reservationRepository.findByIdForUpdate(id)
                .filter(reservation -> reservation.isPersonalInfoExpired(now))
                .map(reservation -> {
                    reservation.destroyPersonalInfo(now);
                    eventPublisher.publishEvent(new ReservationPersonalInfoDestroyed(reservation.getId()));
                    return true;
                })
                .orElse(false);
    }
}
