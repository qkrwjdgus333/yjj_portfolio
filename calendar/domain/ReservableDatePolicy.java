package com.hkcmc.yeonjije_reservation.calendar.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

// 예약 가능일 판단을 CALENDAR 조회 뒤에 숨긴다. 예약 쪽은 "그날 예약할 수 있나"만 묻는다
// 예약 가능일 = 오늘부터 3개월 뒤 같은 날짜까지(신청 기간) && CALENDAR의 is_reservable
@Component
@RequiredArgsConstructor
public class ReservableDatePolicy {

    // 신청 기간: 오늘 + 3개월 같은 날짜까지 (11/19 → 2/19, 말일은 맞춰짐 11/30 → 2/28)
    // 바꾸면 오류 문구(ErrorCode.RESERVATION_TOO_FAR)도 같이 바꾼다. 그래서 설정 파일이 아니라 코드에 둔다
    public static final int MAX_MONTHS_AHEAD = 3;

    private final CalendarDayRepository calendarDayRepository;
    private final Clock clock;

    // 신청할 수 있는 마지막 날 (이날까지 포함)
    public LocalDate lastReservableDate() {
        return LocalDate.now(clock).plusMonths(MAX_MONTHS_AHEAD);
    }

    // 신청 기간 밖이거나, CALENDAR에 행이 없거나(올해·내년 밖), 주말·공휴일·휴관일이면 예약 불가
    @Transactional(readOnly = true)
    public boolean isReservable(LocalDate date) {
        return isWithinWindow(date) && isOpenDay(date);
    }

    // 검사 순서: 신청 기간(RESERVATION_TOO_FAR) → 예약 가능일(NOT_RESERVABLE_DATE)
    public void validate(LocalDate date) {
        if (!isWithinWindow(date)) {
            throw new BusinessException(ErrorCode.RESERVATION_TOO_FAR);
        }
        if (!isOpenDay(date)) {
            throw new BusinessException(ErrorCode.NOT_RESERVABLE_DATE);
        }
    }

    // 오늘부터 신청 기간 끝까지 중 공휴일·휴관일인 날 (예약을 받은 뒤 휴일이 된 날의 자동 거절, 명세 1-13)
    // 주말은 넣지 않는다: 처음부터 신청을 받지 않는 날이라 예약이 생기지 않는다
    @Transactional(readOnly = true)
    public List<LocalDate> holidaysAhead() {
        return calendarDayRepository.findAllByDateBetweenOrderByDateAsc(LocalDate.now(clock), lastReservableDate())
                .stream()
                .filter(CalendarDay::isHoliday)
                .map(CalendarDay::getDate)
                .toList();
    }

    private boolean isWithinWindow(LocalDate date) {
        return !date.isAfter(lastReservableDate());
    }

    private boolean isOpenDay(LocalDate date) {
        return calendarDayRepository.findById(date)
                .map(CalendarDay::isReservable)
                .orElse(false);
    }
}
