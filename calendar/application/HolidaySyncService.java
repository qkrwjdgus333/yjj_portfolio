package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 올해·내년 CALENDAR에 공휴일과 매년 휴관일을 반영한다. 스케줄러가 매일 04:00과 서버 시작 때 부른다
@Slf4j
@Service
@RequiredArgsConstructor
public class HolidaySyncService {

    static final int MAX_CONSECUTIVE_FETCH_FAILURES = 3;

    private final HolidaySource holidaySource;
    private final HolidaySyncTransaction syncTransaction;
    private final CalendarInitializer calendarInitializer;
    private final CalendarProperties calendarProperties;
    private final Clock clock;

    public void sync() {
        // 해가 바뀌어도 재시작 없이 내년 행이 생기게, 빠진 날짜 행부터 만든다
        // 실패해도(DB 오류, 동시에 만들다 중복 키 등) 이미 있는 행의 공휴일 반영은 계속한다
        try {
            calendarInitializer.createMissingDays();
        } catch (RuntimeException e) {
            log.error("CALENDAR 날짜 행 만들기 실패 - 있는 행만 반영: error={}", e.getClass().getName());
        }

        boolean apiConfigured = holidaySource.isConfigured();
        if (!apiConfigured) {
            log.warn("공휴일 API 키(운영 YJJ_HOLIDAY_API_KEY·개발 HOLIDAY_API_KEY)가 없어 공휴일 조회를 건너뜀. 주말과 매년 휴관일만 막힌다");
        }

        int thisYear = LocalDate.now(clock).getYear();
        YearMonth first = YearMonth.of(thisYear, 1);
        YearMonth last = YearMonth.of(thisYear + 1, 12);
        int failed = 0;
        int changed = 0;
        int consecutiveFetchFailures = 0;
        boolean callApi = apiConfigured;
        for (YearMonth month = first; !month.isAfter(last); month = month.plusMonths(1)) {
            try {
                MonthResult result = syncMonth(month, callApi);
                changed += result.changed();
                if (result.fetchFailed() || (apiConfigured && !callApi)) {
                    failed++;
                }
                consecutiveFetchFailures = result.fetchFailed() ? consecutiveFetchFailures + 1 : 0;
            } catch (RuntimeException e) {
                // DB 오류 등 (조회 실패는 syncMonth가 처리). 그 달만 건너뛰고 다음 실행에서 다시 한다
                failed++;
                log.error("공휴일 반영 실패: month={}, error={}", month, e.getClass().getName());
            }
            // API가 멈췄으면 남은 달을 하나하나 기다리지 않는다 (24달 × 타임아웃 8초 ≈ 3분 → 3달 ≈ 24초). 남은 달은 휴관일만
            if (callApi && consecutiveFetchFailures >= MAX_CONSECUTIVE_FETCH_FAILURES) {
                callApi = false;
                log.warn("공휴일 조회가 연속 {}번 실패해 이번 실행은 남은 달 조회를 건너뜀 (다음 04:00에 다시)",
                        MAX_CONSECUTIVE_FETCH_FAILURES);
            }
        }
        String note = "";
        if (!apiConfigured) {
            note = " (API 없이 매년 휴관일만)";
        } else if (!callApi) {
            note = " (조회 연속 실패로 남은 달은 휴관일만)";
        }
        log.info("공휴일 동기화: {} ~ {}, 실패 {}달, 바뀐 날 {}일{}", first, last, failed, changed, note);
    }

    private MonthResult syncMonth(YearMonth month, boolean apiConfigured) {
        List<Holiday> closedDays = calendarProperties.closedDaysIn(month);
        if (!apiConfigured) {
            return new MonthResult(syncTransaction.applyMonth(month, closedDays, false), false);
        }
        List<Holiday> holidays;
        try {
            holidays = holidaySource.fetchMonth(month);
        } catch (HolidayFetchException e) {
            // 그 달의 공휴일은 그대로 두고(지우지 않음) 매년 휴관일만 표시한다. 다음 실행에서 다시 조회한다
            log.warn("공휴일 조회 실패, 이 달의 공휴일은 그대로 둠: {}", e.getMessage());
            return new MonthResult(syncTransaction.applyMonth(month, closedDays, false), true);
        }
        // 같은 날이면 API 이름이 먼저 (예: 대체공휴일과 창립기념일이 겹치면 대체공휴일)
        List<Holiday> merged = new ArrayList<>(holidays);
        merged.addAll(closedDays);
        return new MonthResult(syncTransaction.applyMonth(month, merged, true), false);
    }

    private record MonthResult(int changed, boolean fetchFailed) {
    }
}
