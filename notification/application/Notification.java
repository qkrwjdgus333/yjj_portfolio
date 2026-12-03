package com.hkcmc.yeonjije_reservation.notification.application;

import com.hkcmc.yeonjije_reservation.notification.domain.NotificationChannel;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationType;

// 보낼 알림 1건 (받는 사람 1명). 문구는 ReservationMessageComposer가 만든다
public record Notification(
        Long reservationId,
        NotificationType type,
        NotificationChannel channel,
        String recipient,
        String subject,
        String body) {
}
