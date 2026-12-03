package com.hkcmc.yeonjije_reservation.notification.application;

import java.util.List;
import java.util.function.Function;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.hkcmc.yeonjije_reservation.global.config.AsyncConfig;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationApproved;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationCreated;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRejected;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 예약 이벤트를 받아 알림을 보낸다. 예약 도메인은 알림을 모른다
// AFTER_COMMIT: 신청·승인·거절이 DB에 확정된 뒤에만 보낸다 (롤백되면 안 보냄)
// @Async: 응답을 기다리게 하지 않고, 락이 풀린 뒤 별도 스레드에서 보낸다. 알림이 실패해도 예약 처리는 그대로다
// app.notification.enabled=false면 리스너를 만들지 않는다 (알림과 상관없는 통합 테스트용)
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.notification.enabled", havingValue = "true", matchIfMissing = true)
public class ReservationNotificationListener {

    private final ReservationMessageComposer composer;
    private final NotificationDispatcher dispatcher;

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(ReservationCreated event) {
        notify(event.reservationId(), composer::created);
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApproved(ReservationApproved event) {
        notify(event.reservationId(), composer::approved);
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRejected(ReservationRejected event) {
        notify(event.reservationId(), id -> composer.rejected(id, event.wasApproved()));
    }

    // 문구를 만들다 실패해도(예: 예약이 그사이 지워짐) 예외를 밖으로 던지지 않고 로그만 남긴다
    private void notify(Long reservationId, Function<Long, List<Notification>> compose) {
        try {
            dispatcher.dispatch(compose.apply(reservationId));
        } catch (RuntimeException e) {
            log.error("알림 준비 실패: reservation_id={}", reservationId, e);
        }
    }
}
