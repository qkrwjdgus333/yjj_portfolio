package com.hkcmc.yeonjije_reservation.global.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// @Scheduled 작업(끝난 승인 대기 자동 거절 등)을 켠다
// 테스트에서는 끈다(application-test.yaml): 테스트 도중 정해진 시각이 되면 작업이 테스트 데이터를 바꿔 결과가 흔들리므로 사실 테스트코드 바이브 코딩했어요
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
