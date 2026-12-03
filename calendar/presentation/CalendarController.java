package com.hkcmc.yeonjije_reservation.calendar.presentation;

import java.time.YearMonth;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hkcmc.yeonjije_reservation.calendar.application.CalendarQueryService;
import com.hkcmc.yeonjije_reservation.calendar.application.CalendarResponse;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CalendarController {

    // 연도 4자리 + 월 01~12. YearMonth로 바로 받으면 "+20260-01" 같은 5자리 연도가 통과해 DB 조회에서 500이 난다
    static final String MONTH_PATTERN = "^\\d{4}-(0[1-9]|1[0-2])$";

    private final CalendarQueryService calendarQueryService;

    // U1. 달력: 예약 불가일(주말·공휴일)과 예약 있는 날(초록 점)
    @GetMapping("/calendar")
    public CalendarResponse getCalendar(
            @RequestParam(required = false)
            @NotBlank(message = "조회할 달을 입력해 주세요.")
            @Pattern(regexp = MONTH_PATTERN, message = "달은 yyyy-MM 형식으로 입력해 주세요.") String month) {
        return calendarQueryService.getMonth(YearMonth.parse(month));
    }
}
