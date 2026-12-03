package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import com.hkcmc.yeonjije_reservation.calendar.domain.ClosedDateType;

// U1 응답: 그 달의 예약 불가일과 승인 완료 예약이 있는 날
public record CalendarResponse(YearMonth month, LocalDate today, List<ClosedDate> closedDates, List<LocalDate> reservedDates) {

    public record ClosedDate(LocalDate date, ClosedDateType type, String name) {
    }
}
