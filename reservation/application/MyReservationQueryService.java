package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.reservation.domain.PhoneNumber;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyReservationQueryService {

    private final ReservationRepository reservationRepository;
    private final Clock clock;

    private static final Set<ReservationStatus> TERMINAL = EnumSet.of(ReservationStatus.REJECTED, ReservationStatus.CANCELED);

    // 표시 순서: 거절·취소는 맨 아래로, 나머지는 금일과 가까운 순(오늘 이후는 가까운 날 먼저, 지난 예약은 최근 순).
    // 거절·취소끼리도 같은 날짜 기준. 같은 날이면 시작 시각 빠른 순, 그래도 같으면 저장소 순서(신청 최신순)를 유지한다
    private static Comparator<Reservation> displayOrder(LocalDate today) {
        return Comparator
                .comparingInt((Reservation reservation) -> TERMINAL.contains(reservation.getStatus()) ? 1 : 0)
                .thenComparingInt(reservation -> reservation.getReservationDate().isBefore(today) ? 1 : 0)
                .thenComparingLong(reservation -> reservation.getReservationDate().isBefore(today)
                        ? -reservation.getReservationDate().toEpochDay()
                        : reservation.getReservationDate().toEpochDay())
                .thenComparing(reservation -> reservation.getTime().slots().startTimes().get(0));
    }

    // U4. 성함 + 연락처가 모두 맞는 예약 (4가지 상태 모두). 하나라도 틀리면 빈 목록 (어느 것이 틀렸는지 알려주지 않는다)
    // 거절·취소는 맨 아래, 나머지는 금일과 가까운 순 (2026-11-27 프론트 요청, 신청 최신순에서 바꿈). 동점은 신청 최신순 유지(안정 정렬)
    public MyReservationsResponse findMine(String name, String phone) {
        LocalDate today = LocalDate.now(clock);
        List<Reservation> ordered = reservationRepository
                .findAllByApplicant_PhoneAndApplicant_NameOrderByCreatedAtDescIdDesc(PhoneNumber.of(phone).value(), name.trim())
                .stream()
                .sorted(displayOrder(today))
                .toList();
        return MyReservationsResponse.of(ordered, LocalDateTime.now(clock));
    }

    // U5. id·성함·연락처·예약번호가 모두 맞아야 상세를 준다. 없는 id와 틀린 값을 구분하지 않고 같은 404
    public ReservationDetailResponse getDetail(Long id, String name, String phone, String reservationCode) {
        PhoneNumber phoneNumber = PhoneNumber.of(phone);
        Reservation reservation = reservationRepository.findWithSlotsById(id)
                .filter(found -> found.isOwnedBy(name, phoneNumber, reservationCode))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
        return ReservationDetailResponse.of(reservation, LocalDateTime.now(clock));
    }
}
