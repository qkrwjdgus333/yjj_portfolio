package com.hkcmc.yeonjije_reservation.calendar.domain;

// 예약할 수 없는 날의 이유 (U1 closed_dates[].type)
public enum ClosedDateType {
    WEEKEND,     // 주말
    HOLIDAY,     // 공휴일 (주말이면서 공휴일이어도 이 값)
    UNAVAILABLE  // CALENDAR에 행이 없는 날 (올해·내년 밖)
}
