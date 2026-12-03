package com.hkcmc.yeonjije_reservation.notification.application;

import com.hkcmc.yeonjije_reservation.notification.domain.NotificationChannel;

// 발송 수단 하나 (이메일, 카카오톡). 실패하면 예외를 던지고, 결과 기록은 NotificationDispatcher가 한다
// 카카오톡은 비즈니스 채널·템플릿 심사가 필요해 이번 범위에서 구현하지 않는다
public interface NotificationSender {

    NotificationChannel channel();

    void send(Notification notification);
}
