package com.hkcmc.yeonjije_reservation.notification.infra;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import com.hkcmc.yeonjije_reservation.notification.application.Notification;
import com.hkcmc.yeonjije_reservation.notification.application.NotificationSender;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationChannel;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;

// 실제 메일 서버(SMTP)로 보낸다. app.mail.mode=smtp일 때만 켜지고, 그때는 LoggingEmailSender 대신 쓰인다
// 서버 주소·계정·비밀번호는 spring.mail.* (환경 변수 운영 YJJ_MAIL_*, 개발 MAIL_HOST·MAIL_USERNAME·MAIL_PASSWORD 등, 코드·git에 넣지 않는다)
// 발송 실패는 예외로 던진다: NotificationDispatcher가 잡아 NOTIFICATION_LOG에 FAILED로 남긴다 (예약 처리는 되돌리지 않는다)
@Slf4j
@Component
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "smtp")
public class SmtpEmailSender implements NotificationSender {

    private final JavaMailSender mailSender;
    private final String from;

    // 설정이 빠지거나 틀리면 서버를 시작하지 않는다: 켜 놓고 메일이 하나도 안 나가는 것보다 낫다 (점검 6 M1)
    // 서버 주소가 비면 localhost로, 계정이 비면 인증 실패로 메일마다 실패한다. 비밀번호 값은 메시지에 넣지 않는다
    public SmtpEmailSender(JavaMailSender mailSender, @Value("${app.mail.from:}") String from,
            @Value("${spring.mail.host:}") String host, @Value("${spring.mail.username:}") String username,
            @Value("${spring.mail.password:}") String password) {
        requireText(host, "메일 서버 주소(spring.mail.host, 환경 변수 운영 YJJ_MAIL_HOST·개발 MAIL_HOST)");
        requireText(username, "메일 계정(spring.mail.username, 환경 변수 운영 YJJ_MAIL_USERNAME·개발 MAIL_USERNAME)");
        requireText(password, "메일 비밀번호(spring.mail.password, 환경 변수 운영 YJJ_MAIL_PASSWORD·개발 MAIL_PASSWORD)");
        requireText(from, "보내는 주소(app.mail.from, 환경 변수 운영 YJJ_MAIL_FROM·개발 MAIL_FROM)");
        try {
            new InternetAddress(from.strip(), true); // 엄격 검사: 형식이 틀리면 메일마다 실패하므로 시작 때 막는다
        } catch (AddressException e) {
            throw new IllegalStateException("보내는 주소(YJJ_MAIL_FROM·MAIL_FROM) 형식이 틀립니다: " + from.strip());
        }
        this.mailSender = mailSender;
        this.from = from.strip();
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("app.mail.mode=smtp인데 " + name + "가 비어 있습니다.");
        }
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public void send(Notification notification) {
        mailSender.send(toMessage(notification));
        // 로그에는 본문(이름·연락처)을 남기지 않고 받는 사람은 가린다 (LoggingEmailSender와 같은 기준)
        log.info("[메일 발송] reservation_id={}, type={}, to={}", notification.reservationId(), notification.type(),
                EmailMask.mask(notification.recipient()));
    }

    // 한글 제목·본문이 깨지지 않게 UTF-8로 만든다. 본문은 일반 텍스트
    MimeMessage toMessage(Notification notification) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(singleAddress(notification.recipient()));
            helper.setSubject(notification.subject());
            helper.setText(notification.body(), false);
        } catch (MessagingException e) {
            throw new MailPreparationException("메일을 만들 수 없습니다", e);
        }
        return message;
    }

    // 받는 사람은 주소 하나만 보낸다 (점검 6 M2). 신청 때 형식을 막지만, 그 전에 저장된 예약도 있어서 보낼 때 한 번 더 본다
    // 엄격 모드로 읽고, 그룹("그룹:a@b.co;")·여러 주소·이름 붙은 주소("김철수 <a@b.co>")는 실패로 던진다 (알림 로그에 FAILED)
    static InternetAddress singleAddress(String recipient) throws AddressException {
        InternetAddress[] parsed = InternetAddress.parseHeader(recipient, true);
        if (parsed.length != 1 || parsed[0].isGroup() || !recipient.strip().equals(parsed[0].getAddress())) {
            throw new AddressException("받는 사람은 이메일 주소 하나여야 합니다", recipient);
        }
        parsed[0].validate();
        return parsed[0];
    }
}
