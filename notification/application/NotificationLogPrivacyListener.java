package com.hkcmc.yeonjije_reservation.notification.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.notification.domain.NotificationLog;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationLogRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationPersonalInfoDestroyed;

import lombok.RequiredArgsConstructor;

// 예약의 개인정보를 파기하면 알림 기록의 신청자 이메일도 지운다
// @EventListener(커밋 전, 같은 스레드): 예약 파기와 같은 트랜잭션이라 둘 중 하나만 지워지는 일이 없다
// ReservationNotificationListener와 달리 app.notification.enabled로 끄지 않는다 (파기는 알림 발송과 상관없이 늘 해야 한다)
@Component
@RequiredArgsConstructor
public class NotificationLogPrivacyListener {

    private final NotificationLogRepository notificationLogRepository;

    // MANDATORY: 트랜잭션 밖에서 이 이벤트가 나오면 바로 실패시킨다 (점검 7 L2)
    // 트랜잭션 없이 불리면 기록을 고쳐도 저장되지 않고 조용히 넘어가기 때문 (예: 나중에 다른 곳에서 이 이벤트를 낼 때)
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onPersonalInfoDestroyed(ReservationPersonalInfoDestroyed event) {
        notificationLogRepository.findAllByReservation_Id(event.reservationId())
                .forEach(NotificationLog::erasePersonalInfo);
    }
}
