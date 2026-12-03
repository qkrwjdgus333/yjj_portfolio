package com.hkcmc.yeonjije_reservation.notification.infra;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.hkcmc.yeonjije_reservation.notification.application.Notification;
import com.hkcmc.yeonjije_reservation.notification.application.NotificationSender;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationChannel;

import lombok.extern.slf4j.Slf4j;

// 1단계: 실제 메일 대신 로그로 출력한다 (동작을 확인한 뒤 SMTP로 바꾼다)
// app.mail.mode=log(기본)일 때 켜진다. smtp면 SmtpEmailSender가 대신 실제로 보낸다 (테스트는 항상 log)
// 로그는 오래 남고 여러 사람이 보므로 개인정보를 남기지 않는다: 본문(이름·연락처·이메일이 들어 있음)은 빼고 받는 사람은 가린다
// 제목에는 예약번호만 들어간다. 본문 내용은 ReservationMessageComposerTest로 확인한다
@Slf4j
@Component
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "log", matchIfMissing = true)
public class LoggingEmailSender implements NotificationSender {

    // 운영에서 MAIL_MODE를 빠뜨리면 기본값 log로 정상 시작하고 메일이 아무에게도 가지 않는다 (점검 7 L6)
    // 시작 로그에 이 경고가 있으면 실제 메일을 보내지 않는 상태다 (README 배포 뒤 확인)
    public LoggingEmailSender() {
        log.warn("메일 발송 모드: log - 실제 메일을 보내지 않고 서버 로그에만 남깁니다. 운영이면 YJJ_MAIL_MODE를 빼거나 YJJ_MAIL_MODE=smtp, 개발 PC면 MAIL_MODE=smtp를 넣어 주세요.");
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public void send(Notification notification) {
        log.info("[메일 발송(로그)] reservation_id={}, type={}, to={}, subject={}", notification.reservationId(),
                notification.type(), EmailMask.mask(notification.recipient()), notification.subject());
    }
}
