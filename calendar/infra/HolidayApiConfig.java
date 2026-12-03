package com.hkcmc.yeonjije_reservation.calendar.infra;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.hkcmc.yeonjije_reservation.calendar.application.CalendarProperties;

// 공휴일 동기화 설정: 공휴일 API(HolidayApiProperties)와 매년 휴관일(CalendarProperties)
@Configuration
@EnableConfigurationProperties({ HolidayApiProperties.class, CalendarProperties.class })
public class HolidayApiConfig {

    // 외부 API가 멈춰도 동기화가 끝없이 기다리지 않게 (연결 3초, 읽기 5초)
    @Bean
    PublicHolidayApiClient publicHolidayApiClient(HolidayApiProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        return new PublicHolidayApiClient(properties, RestClient.builder().requestFactory(requestFactory));
    }
}
