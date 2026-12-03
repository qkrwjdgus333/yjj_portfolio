package com.hkcmc.yeonjije_reservation.calendar.domain;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CalendarDayRepository extends JpaRepository<CalendarDay, LocalDate> {

    List<CalendarDay> findAllByDateBetweenOrderByDateAsc(LocalDate from, LocalDate to);
}
