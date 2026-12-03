package com.hkcmc.yeonjije_reservation.reservation.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Positive;

// surgeWarnPerHour: 최근 1시간 새 신청이 이 수 이상이면 WARN 로그 (막지는 않고 알아채기만). 기본 20건
// IP를 매번 바꾸는 봇은 IP 요청 제한으로 못 막아서, 접수 메일이 쏟아지는 걸 늦지 않게 알아채려고 둔다
// 값이 빠지면 0이 되어 매시 경고가 나므로, 잘못된 설정이면 서버가 시작하지 않게 검증한다
@Validated
@ConfigurationProperties(prefix = "app.reservation")
public record ReservationLimitProperties(@Positive int surgeWarnPerHour) {
}
