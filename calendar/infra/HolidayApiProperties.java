package com.hkcmc.yeonjije_reservation.calendar.infra;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

// 공공데이터포털 특일 정보(getRestDeInfo) 설정
// serviceKey: 환경 변수 HOLIDAY_API_KEY (Decoding 키). 비어 있으면 동기화를 건너뛴다 (키 없는 개발 PC·테스트에서도 서버가 뜨게)
@Validated
@ConfigurationProperties(prefix = "app.holiday-api")
public record HolidayApiProperties(
        @NotBlank String baseUrl,
        String serviceKey,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout) {

    public boolean hasServiceKey() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    // record 기본 toString은 키를 그대로 찍는다 (로그·시작 실패 메시지에 남지 않게 가린다)
    @Override
    public String toString() {
        return "HolidayApiProperties[baseUrl=" + baseUrl + ", serviceKey=" + (hasServiceKey() ? "***" : "(없음)")
                + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout + "]";
    }
}
