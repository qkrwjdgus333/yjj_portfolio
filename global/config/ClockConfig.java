package com.hkcmc.yeonjije_reservation.global.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    // "현재 시각"은 이 Clock으로만 구한다 (테스트에서 고정 시각으로 바꿀 수 있게 배포시에는 그때 생각해봅시다 ㅠ)
    // 초 단위로만 흐르게 해서 응답·DB 시각에 밀리초가 붙지 않게 한다
    @Bean
    Clock clock() {
        return Clock.tickSeconds(ZoneId.of("Asia/Seoul"));
    }
}
