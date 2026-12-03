package com.hkcmc.yeonjije_reservation.notification.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.hkcmc.yeonjije_reservation.notification.domain.NotificationChannel;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationLog;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationLogRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;

import io.micrometer.core.instrument.Metrics;
import lombok.extern.slf4j.Slf4j;

// 알림을 발송 수단에 맞게 보내고 결과를 NOTIFICATION_LOG에 남긴다
// 발송은 트랜잭션 밖에서 한다 (메일 서버를 기다리는 동안 DB 연결을 잡고 있지 않게). 기록은 건마다 따로 저장
// 기록은 항상 새 트랜잭션(REQUIRES_NEW)으로 저장한다 (점검 6 M3)
// 알림 스레드가 다 차면 커밋한 요청 스레드가 커밋 직후에 직접 보내는데(AsyncConfig의 CallerRunsPolicy),
// 그때 그냥 저장하면 이미 끝난 원래 트랜잭션에 붙어 DB에 들어가지 않는다
@Slf4j
@Service
public class NotificationDispatcher {

    static final String ATTEMPTS_METRIC = "yjj.notification.attempts";

    private final Map<NotificationChannel, NotificationSender> senders = new EnumMap<>(NotificationChannel.class);
    private final NotificationLogRepository notificationLogRepository;
    private final ReservationRepository reservationRepository;
    private final Clock clock;
    private final TransactionTemplate requiresNew;

    // 메일 발송기는 정확히 하나여야 서버가 시작한다 (점검 6 M1)
    // MAIL_MODE가 빈 값·오타면 로그·SMTP 발송기가 둘 다 안 떠서, 그대로 두면 모든 메일이 조용히 실패한다
    // 카카오는 발송기를 두지 않기로 했으므로(이메일만) 검사하지 않는다
    public NotificationDispatcher(List<NotificationSender> senders, NotificationLogRepository notificationLogRepository,
            ReservationRepository reservationRepository, Clock clock, PlatformTransactionManager transactionManager) {
        for (NotificationSender sender : senders) {
            if (this.senders.putIfAbsent(sender.channel(), sender) != null) {
                throw new IllegalStateException(sender.channel() + " 발송기가 둘 이상입니다: "
                        + this.senders.get(sender.channel()).getClass().getSimpleName() + ", "
                        + sender.getClass().getSimpleName());
            }
        }
        if (!this.senders.containsKey(NotificationChannel.EMAIL)) {
            throw new IllegalStateException(
                    "메일 발송기가 없습니다. app.mail.mode(환경 변수 운영 YJJ_MAIL_MODE·개발 MAIL_MODE)는 log 또는 smtp여야 합니다.");
        }
        this.notificationLogRepository = notificationLogRepository;
        this.reservationRepository = reservationRepository;
        this.clock = clock;
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // 한 건이 실패해도 나머지는 계속 보낸다
    public void dispatch(List<Notification> notifications) {
        notifications.forEach(this::dispatch);
    }

    private void dispatch(Notification notification) {
        Reservation reservation = reservationRepository.getReferenceById(notification.reservationId());
        NotificationLog result;
        String outcome = "success";
        try {
            NotificationSender sender = senders.get(notification.channel());
            if (sender == null) {
                throw new IllegalStateException(notification.channel() + " 발송 수단이 없습니다.");
            }
            sender.send(notification);
            result = NotificationLog.success(reservation, notification.type(), notification.channel(),
                    notification.recipient(), LocalDateTime.now(clock));
        } catch (RuntimeException e) {
            // 오류 문구·스택은 로그에 남기지 않는다: 메일 발송 오류는 문구에 받는 사람 주소가 들어 있곤 하다 (예: "Invalid Addresses: ...")
            // 자세한 문구는 NOTIFICATION_LOG.error_message에 남는다 (DB에는 받는 사람도 이미 저장됨)
            log.error("알림 발송 실패: reservation_id={}, type={}, channel={}, error={}", notification.reservationId(),
                    notification.type(), notification.channel(), e.getClass().getName());
            result = NotificationLog.failed(reservation, notification.type(), notification.channel(),
                    notification.recipient(), e.getMessage(), LocalDateTime.now(clock));
            outcome = "failed";
        }
        // 모니터링 지표: 종류·수단별 성공·실패 수 (받는 사람은 넣지 않는다). 실패가 늘면 Grafana가 알린다
        Metrics.counter(ATTEMPTS_METRIC, "type", notification.type().name(), "channel", notification.channel().name(),
                "outcome", outcome).increment();
        NotificationLog saved = result;
        requiresNew.executeWithoutResult(status -> notificationLogRepository.save(saved));
    }
}
