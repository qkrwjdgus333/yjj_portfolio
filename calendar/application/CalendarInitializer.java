package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDay;
import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDayRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 올해·내년 CALENDAR 행을 만든다 (주말만 표시). 공휴일은 공휴일 동기화가 채운다
// 서버 시작 때(CalendarStartupListener)와 매일 동기화 전(HolidaySyncService)에 불린다
@Slf4j
@Component
@RequiredArgsConstructor
public class CalendarInitializer {

    private final CalendarDayRepository calendarDayRepository;
    private final Clock clock;

    @Transactional
    public void createMissingDays() {
        int thisYear = LocalDate.now(clock).getYear();
        LocalDate from = LocalDate.of(thisYear, 1, 1);
        LocalDate to = LocalDate.of(thisYear + 1, 12, 31);

        // 이미 있는 행은 건드리지 않는다 (동기화된 공휴일을 덮어쓰지 않게)
        Set<LocalDate> existing = calendarDayRepository.findAllByDateBetweenOrderByDateAsc(from, to).stream()
                .map(CalendarDay::getDate)
                .collect(Collectors.toSet());
        List<CalendarDay> missing = from.datesUntil(to.plusDays(1))
                .filter(date -> !existing.contains(date))
                .map(CalendarDay::of)
                .toList();

        calendarDayRepository.saveAll(missing);
        log.info("CALENDAR 날짜 행 확인: {} ~ {}, 새로 만든 행 {}건", from, to, missing.size());
    }
}
