package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.MonthDay;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.hkcmc.yeonjije_reservation.calendar.domain.CalendarDay;

// 매년 같은 날 막는 회사 휴관일 (예: 05-25 창립기념일). 공휴일 동기화 때 공휴일처럼 반영한다
// 공휴일 API 키가 없거나 조회가 실패해도 이 날들은 막힌다
// 형식이 틀리면(5-25, 02-30, 이름 없음) 서버가 시작하지 않는다: 조용히 안 막히는 것보다 낫다
@ConfigurationProperties(prefix = "app.calendar")
public record CalendarProperties(List<AnnualClosedDay> annualClosedDays) {

    public CalendarProperties {
        annualClosedDays = (annualClosedDays == null) ? List.of() : List.copyOf(annualClosedDays);
    }

    // 그 달에 들어가는 휴관일. 02-29는 윤년에만 + 스트림 재밌죠? 유지보수도 편하지 않을까 싶습니다 누군지는 모르겠지만 화이팅입니다!
    public List<Holiday> closedDaysIn(YearMonth month) {
        return annualClosedDays.stream()
                .filter(day -> day.monthDay().getMonthValue() == month.getMonthValue())
                .filter(day -> day.monthDay().isValidYear(month.getYear()))
                .map(day -> new Holiday(day.monthDay().atYear(month.getYear()), day.name()))
                .toList();
    }

    // date: MM-dd, name: 달력에 보일 이름 (CALENDAR.holiday_name 50자)
    public record AnnualClosedDay(String date, String name) {

        public AnnualClosedDay {
            if (date == null || !date.matches("\\d{2}-\\d{2}")) {
                throw new IllegalArgumentException("매년 휴관일 date는 MM-dd 형식이어야 합니다: " + date);
            }
            try {
                MonthDay.parse("--" + date);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("매년 휴관일 date가 없는 날짜입니다: " + date);
            }
            if (name == null || name.isBlank() || name.strip().length() > CalendarDay.HOLIDAY_NAME_MAX_LENGTH) {
                throw new IllegalArgumentException("매년 휴관일 name은 1~50자여야 합니다: " + date);
            }
            name = name.strip();
        }

        MonthDay monthDay() {
            return MonthDay.parse("--" + date);
        }
    }
}
