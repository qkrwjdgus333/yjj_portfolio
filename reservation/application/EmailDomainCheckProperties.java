package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;

// 신청(U3) 이메일 도메인 MX 확인 (가짜 주소 t.com·test.com 같은 봇 신청 막기)
// enabled: 켜고 끄기. 기본 끔(개발 PC·테스트), 운영(application-prod.yaml)은 켬
// timeout: DNS 조회 한 번을 기다리는 최대 시간. 넘으면 통과시킨다. 기본 2초
// cacheTtl: 같은 도메인 결과를 기억하는 시간. 기본 10분 (알 수 없음 결과는 기억하지 않는다)
@Validated
@ConfigurationProperties(prefix = "app.email-domain-check")
public record EmailDomainCheckProperties(boolean enabled, @NotNull Duration timeout, @NotNull Duration cacheTtl) {
}
