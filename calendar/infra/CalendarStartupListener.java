package com.hkcmc.yeonjije_reservation.calendar.infra;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.hkcmc.yeonjije_reservation.calendar.application.CalendarInitializer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 서버 시작 때 올해·내년 CALENDAR 행을 만든다. 스케줄이 꺼진 테스트에서도 돈다 (테스트가 이 행을 쓴다)
// ApplicationReadyEvent 리스너에서 예외가 나가면 Spring Boot가 서버를 종료시킨다 → 여기서 막는다
// 실패해도 행이 없는 날은 예약 불가로 보므로(ReservableDatePolicy) 안전하고, 매일 04:00 동기화가 다시 만든다
@Slf4j
@Component
@RequiredArgsConstructor
public class CalendarStartupListener {

    private final CalendarInitializer calendarInitializer;

    @EventListener(ApplicationReadyEvent.class)
    public void createMissingDays() {
        try {
            calendarInitializer.createMissingDays();
        } catch (RuntimeException e) {
            log.error("서버 시작 때 CALENDAR 날짜 행 만들기 실패 - 서버는 계속 동작하고 04:00 동기화에서 다시 시도: error={}",
                    e.getClass().getName());
        }
    }
}
