package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDay;
import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDayRepository;

import lombok.RequiredArgsConstructor;

// 한 달치 공휴일을 CALENDAR에 반영한다. 달마다 따로 트랜잭션 (외부 API 호출은 트랜잭션 밖에서 끝낸 뒤 부른다)
@Component
@RequiredArgsConstructor
class HolidaySyncTransaction {

    private final CalendarDayRepository calendarDayRepository;

    // replace=true: 목록에 없는 날의 공휴일은 해제한다 (API로 그 달 전체를 받았을 때)
    // replace=false: 목록의 날 중 아직 안 막힌 날만 표시하고 나머지는 그대로 둔다 (API 없이 매년 휴관일만 반영할 때)
    // 같은 날이 두 번 있으면 앞의 이름을 쓴다. 바뀐 날 수를 돌려준다
    @Transactional
    public int applyMonth(YearMonth month, List<Holiday> holidays, boolean replace) {
        Map<LocalDate, String> names = new LinkedHashMap<>();
        holidays.forEach(holiday -> names.putIfAbsent(holiday.date(), holiday.name()));

        int changed = 0;
        for (CalendarDay day : calendarDayRepository.findAllByDateBetweenOrderByDateAsc(month.atDay(1),
                month.atEndOfMonth())) {
            String name = names.get(day.getDate());
            if (name == null) {
                if (replace && day.isHoliday()) {
                    day.clearHoliday();
                    changed++;
                }
            } else if (!replace && day.isHoliday()) {
                // 휴관일만 반영할 때 이미 막힌 날은 그대로 둔다 (점검 3 L3)
                // 그날이 공휴일이면 공휴일 이름을 유지 (2026-05-25 "대체공휴일(부처님오신날)"이 "창립기념일"로 바뀌었다 돌아오지 않게)
            } else if (!(day.isHoliday() && name.equals(day.getHolidayName()))) {
                day.markHoliday(name);
                changed++;
            }
        }
        return changed;
    }
}
