package com.hkcmc.yeonjije_reservation.calendar.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import org.springframework.data.domain.Persistable;

import com.hkcmc.yeonjije_reservation.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// CALENDAR 테이블의 하루. java.util.Calendar와 헷갈리지 않게 클래스 이름은 CalendarDay
// id(날짜)를 직접 넣는 엔티티라 Persistable로 새 행인지 알려준다 (없으면 save할 때마다 SELECT 후 INSERT)
@Getter
@Entity
@Table(name = "calendar")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CalendarDay extends BaseTimeEntity implements Persistable<LocalDate> {

    // 공휴일·휴관일 이름 최대 길이 (holiday_name 컬럼). 외부 API 이름과 휴관일 설정이 이 길이를 따른다
    public static final int HOLIDAY_NAME_MAX_LENGTH = 50;

    @Id
    @Column(name = "cal_date")
    private LocalDate date;

    @Transient
    @Getter(AccessLevel.NONE)
    private boolean newRow = true;

    @Column(name = "is_weekend", nullable = false)
    private boolean weekend;

    @Column(name = "is_holiday", nullable = false)
    private boolean holiday;

    @Column(length = HOLIDAY_NAME_MAX_LENGTH)
    private String holidayName;

    // 예약 가능 여부의 유일한 기준 (요일을 코드로 따로 계산하지 않는다)
    @Column(name = "is_reservable", nullable = false)
    private boolean reservable;

    // 새 날짜 행: 주말만 표시, 공휴일은 동기화 때 채운다
    public static CalendarDay of(LocalDate date) {
        CalendarDay day = new CalendarDay();
        day.date = Objects.requireNonNull(date);
        day.weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
        day.refreshReservable();
        return day;
    }

    public void markHoliday(String holidayName) {
        this.holiday = true;
        this.holidayName = holidayName;
        refreshReservable();
    }

    public void clearHoliday() {
        this.holiday = false;
        this.holidayName = null;
        refreshReservable();
    }

    // 예약할 수 없는 이유. 예약할 수 있는 날이면 empty
    public Optional<ClosedDateType> closedType() {
        ClosedDateType type = null;
        if (holiday) {
            type = ClosedDateType.HOLIDAY;
        } else if (weekend) {
            type = ClosedDateType.WEEKEND;
        }
        return Optional.ofNullable(type);
    }

    private void refreshReservable() {
        this.reservable = !(weekend || holiday);
    }

    @Override
    public LocalDate getId() {
        return date;
    }

    @Override
    public boolean isNew() {
        return newRow;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.newRow = false;
    }
}
