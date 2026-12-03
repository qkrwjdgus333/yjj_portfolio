package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.LocalDate;

// 외부에서 받은 공휴일 하루
public record Holiday(LocalDate date, String name) {
}
