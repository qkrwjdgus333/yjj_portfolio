package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hkcmc.yeonjije_reservation.reservation.domain.DailySlots.SlotState;
import com.hkcmc.yeonjije_reservation.reservation.domain.SlotUnavailableReason;

// U2 응답: 그날 슬롯 13개와 선택 가능 여부
public record SlotsResponse(LocalDate date, boolean reservableDate, List<Slot> slots) {

    public static SlotsResponse of(LocalDate date, boolean reservableDate, List<SlotState> states) {
        List<Slot> slots = states.stream()
                .map(state -> new Slot(state.startTime(), state.endTime(), state.available(), state.unavailableReason()))
                .toList();
        return new SlotsResponse(date, reservableDate, slots);
    }

    public record Slot(
            @JsonFormat(pattern = "HH:mm") LocalTime startTime,
            @JsonFormat(pattern = "HH:mm") LocalTime endTime,
            boolean available,
            SlotUnavailableReason unavailableReason) {
    }
}
