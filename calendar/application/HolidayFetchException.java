package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.YearMonth;

import lombok.Getter;

// 한 달치 공휴일을 받지 못함 (연결·응답 코드·형식 오류)
// 원인 예외는 붙이지 않는다: HTTP 클라이언트 예외 문구에는 요청 주소(서비스 키 포함)가 들어 있곤 해서, 로그에 스택을 찍으면 키가 남는다
@Getter
public class HolidayFetchException extends RuntimeException {

    private final YearMonth month;

    public HolidayFetchException(YearMonth month, String reason) {
        super(month + " 공휴일 조회 실패: " + reason);
        this.month = month;
    }
}
