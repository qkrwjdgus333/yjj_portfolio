package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.calendar.application.CalendarResponse.ClosedDate;
import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDay;
import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDayRepository;
import com.hkcmc.yeonjije_reservation.calendar.domain.ClosedDateType;
import com.hkcmc.yeonjije_reservation.calendar.domain.ReservableDatePolicy;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CalendarQueryService {

    private final CalendarDayRepository calendarDayRepository;
    private final ReservableDatePolicy reservableDatePolicy;
    private final ReservationRepository reservationRepository;
    private final Clock clock;

    public CalendarResponse getMonth(YearMonth month) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();

        Map<LocalDate, CalendarDay> days = calendarDayRepository.findAllByDateBetweenOrderByDateAsc(from, to).stream()
                .collect(Collectors.toMap(CalendarDay::getDate, Function.identity()));
        LocalDate lastReservable = reservableDatePolicy.lastReservableDate();
        List<ClosedDate> closedDates = from.datesUntil(to.plusDays(1))
                .map(date -> closedDateOf(date, days.get(date), lastReservable))
                .flatMap(Optional::stream)
                .toList();

        // 초록 점은 승인 완료만
        List<LocalDate> reservedDates = reservationRepository.findReservationDates(ReservationStatus.APPROVED, from, to);

        return new CalendarResponse(month, LocalDate.now(clock), closedDates, reservedDates);
    }

    // 신청 기간(오늘 + 3개월) 밖이거나 CALENDAR 행이 없는 날은 UNAVAILABLE, 예약할 수 있는 날은 empty
    // 지난 날짜는 그대로 둔다 (프론트가 today로 막는다고 했음)
    private static Optional<ClosedDate> closedDateOf(LocalDate date, CalendarDay day, LocalDate lastReservable) {
        Optional<ClosedDate> closedDate = Optional.of(new ClosedDate(date, ClosedDateType.UNAVAILABLE, null));
        if (day != null && !date.isAfter(lastReservable)) {
            closedDate = day.closedType().map(type -> new ClosedDate(date, type, day.getHolidayName()));
        }
        return closedDate;
    }
}
