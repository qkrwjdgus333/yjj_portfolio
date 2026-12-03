package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationSlots;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// U4 응답. 예약번호는 넣지 않는다 (상세를 볼 때 사용자가 직접 입력하는 본인 확인 값)
public record MyReservationsResponse(List<MyReservation> reservations) {

    public static MyReservationsResponse of(List<Reservation> reservations, LocalDateTime now) {
        return new MyReservationsResponse(reservations.stream().map(reservation -> MyReservation.from(reservation, now)).toList());
    }

    // 카드 한 장: 날짜, 시간, 제목(= 예약 목적), 상태 배지
    // cancelable: 목록의 취소 버튼 표시 여부. U5 상세와 같은 기준(Reservation.isCancelable)이라 화면이 날짜로 따로 계산하지 않는다
    public record MyReservation(Long id, ReservationStatus status, LocalDate date, List<String> slots,
            List<String> timeRanges, String title, boolean cancelable) {

        static MyReservation from(Reservation reservation, LocalDateTime now) {
            ReservationSlots slots = reservation.getTime().slots();
            return new MyReservation(reservation.getId(), reservation.getStatus(), reservation.getReservationDate(),
                    slots.toStrings(), slots.toRanges(), reservation.getPurpose(), reservation.isCancelable(now));
        }
    }
}
