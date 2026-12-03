package com.hkcmc.yeonjije_reservation.notification.domain;

import java.time.LocalDateTime;
import java.util.Objects;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 알림 발송 1건의 결과. 발송마다 성공·실패를 남긴다 (실패해도 예약 처리는 되돌리지 않는다)
@Getter
@Entity
@Table(name = "notification_log")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationLog {

    public static final int MAX_ERROR_MESSAGE_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false,
            foreignKey = @ForeignKey(name = "FK_NOTIFICATION_LOG_RESERVATION"))
    private Reservation reservation;

    // MySQL ENUM이 아니라 VARCHAR로, CHECK 제약도 두지 않는다 (값이 늘어도 DB를 고칠 필요가 없게, V1__init.sql)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private NotificationChannel channel;

    @Column(nullable = false, length = 100) // 이메일 주소
    private String recipient;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private NotificationStatus status;

    @Column(length = MAX_ERROR_MESSAGE_LENGTH)
    private String errorMessage;

    @Column(nullable = false)
    private LocalDateTime sentAt;

    public static NotificationLog success(Reservation reservation, NotificationType type, NotificationChannel channel,
            String recipient, LocalDateTime sentAt) {
        return create(reservation, type, channel, recipient, NotificationStatus.SUCCESS, null, sentAt);
    }

    // 실패 사유는 길면 잘라서 남긴다
    public static NotificationLog failed(Reservation reservation, NotificationType type, NotificationChannel channel,
            String recipient, String errorMessage, LocalDateTime sentAt) {
        String message = (errorMessage == null) ? "알 수 없는 오류" : errorMessage;
        if (message.length() > MAX_ERROR_MESSAGE_LENGTH) {
            message = message.substring(0, MAX_ERROR_MESSAGE_LENGTH);
        }
        return create(reservation, type, channel, recipient, NotificationStatus.FAILED, message, sentAt);
    }

    // 예약의 개인정보를 파기할 때 신청자에게 보낸 기록의 받는 사람을 지운다 (2026-11-20 결정)
    // 오류 문구에도 주소가 들어 있곤 해서(예: "Invalid Addresses: ...") 같이 지운다. 관리자에게 보낸 승인 요청은 직원 정보라 남긴다
    // 성공·실패와 보낸 시각은 남는다
    public void erasePersonalInfo() {
        if (type == NotificationType.ADMIN_REQUEST) {
            return;
        }
        this.recipient = "";
        this.errorMessage = null;
    }

    private static NotificationLog create(Reservation reservation, NotificationType type, NotificationChannel channel,
            String recipient, NotificationStatus status, String errorMessage, LocalDateTime sentAt) {
        NotificationLog log = new NotificationLog();
        log.reservation = Objects.requireNonNull(reservation);
        log.type = Objects.requireNonNull(type);
        log.channel = Objects.requireNonNull(channel);
        log.recipient = Objects.requireNonNull(recipient);
        log.status = status;
        log.errorMessage = errorMessage;
        log.sentAt = Objects.requireNonNull(sentAt);
        return log;
    }
}
