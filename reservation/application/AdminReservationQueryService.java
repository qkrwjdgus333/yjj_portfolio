package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.reservation.application.AdminReservationsResponse.AdminReservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ConflictType;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminReservationQueryService {

    public static final int PAGE_SIZE = 10;

    // 겹침을 따지는 상대: 승인 대기·승인 완료 (거절·취소는 자리를 차지하지 않는다)
    private static final List<ReservationStatus> CONFLICT_TARGETS =
            List.of(ReservationStatus.PENDING, ReservationStatus.APPROVED);

    // 신청 최신순. 같은 시각이면 나중에 저장된 것(id 큰 것) 먼저
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    // 승인 대기 탭: 이용일 가까운 순, 같은 날이면 먼저 신청한 것 먼저 (이용 시간이 끝난 승인 대기는 자동 거절돼 지난 날짜가 남지 않는다)
    private static final Sort NEAREST_DATE_FIRST =
            Sort.by(Sort.Order.asc("reservationDate"), Sort.Order.asc("createdAt"), Sort.Order.asc("id"));

    // 하이픈·공백을 뺀 검색어가 숫자만이면 연락처 검색
    private static final Pattern DIGITS = Pattern.compile("^\\d+$");

    private final ReservationRepository reservationRepository;
    private final Clock clock;

    // A4. 탭(상태) 안에서 10건씩. 승인 대기는 이용일 가까운 순, 그 밖의 탭은 신청 최신순. 개인정보를 파기한 예약은 빠진다
    // 검색어는 숫자만이면 연락처, 그 외는 이름 부분 일치. 빈 검색어는 검색 안 함
    // 승인 대기 탭만 겹침(conflict_type)을 계산한다. 쿼리: 페이지 1 + 슬롯 1 + (승인 대기 탭이면) 같은 날 예약 1 + 건수 1
    public AdminReservationsResponse findList(ReservationStatus status, String keyword, int page) {
        Sort sort = (status == ReservationStatus.PENDING) ? NEAREST_DATE_FIRST : NEWEST_FIRST;
        Pageable pageable = PageRequest.of(page - 1, PAGE_SIZE, sort);
        Slice<Reservation> slice = search(status, keyword, pageable);
        List<Reservation> reservations = slice.getContent();
        if (!reservations.isEmpty()) {
            reservationRepository.findAllWithSlotsByIdIn(reservations.stream().map(Reservation::getId).toList());
        }

        List<Reservation> sameDayReservations = sameDayReservationsOf(status, reservations);
        List<AdminReservation> items = reservations.stream()
                .map(reservation -> AdminReservation.of(reservation,
                        conflictTypeOf(reservation, status, sameDayReservations)))
                .toList();
        long pendingCount = reservationRepository.countByStatus(ReservationStatus.PENDING);
        return new AdminReservationsResponse(status, pendingCount, page, PAGE_SIZE, slice.hasNext(), items);
    }

    private Slice<Reservation> search(ReservationStatus status, String keyword, Pageable pageable) {
        String trimmed = (keyword == null) ? "" : keyword.trim();
        String compact = trimmed.replaceAll("[\\s-]", "");
        Slice<Reservation> slice;
        if (trimmed.isEmpty()) {
            slice = reservationRepository.findByStatusAndPersonalInfoDestroyedAtIsNull(status, pageable);
        } else if (DIGITS.matcher(compact).matches()) {
            slice = reservationRepository.findByStatusAndPersonalInfoDestroyedAtIsNullAndApplicant_PhoneContaining(
                    status, compact, pageable);
        } else {
            slice = reservationRepository.findByStatusAndPersonalInfoDestroyedAtIsNullAndApplicant_NameContaining(
                    status, trimmed, pageable);
        }
        return slice;
    }

    // 승인 대기 탭이면 페이지에 나온 날짜들의 승인 대기·승인 완료 예약을 한 번에 읽는다
    private List<Reservation> sameDayReservationsOf(ReservationStatus tab, List<Reservation> reservations) {
        List<Reservation> sameDay = List.of();
        if (tab == ReservationStatus.PENDING && !reservations.isEmpty()) {
            Set<LocalDate> dates = reservations.stream().map(Reservation::getReservationDate).collect(Collectors.toSet());
            sameDay = reservationRepository.findAllByReservationDateInAndStatusIn(dates, CONFLICT_TARGETS);
        }
        return sameDay;
    }

    // 회의실이 하나뿐이지만 같은 회의실 예약끼리만 비교한다 (conflictType은 날짜·슬롯만 본다)
    private static ConflictType conflictTypeOf(Reservation reservation, ReservationStatus tab,
            List<Reservation> sameDayReservations) {
        ConflictType type = null;
        if (tab == ReservationStatus.PENDING) {
            Long roomId = reservation.getRoom().getId();
            List<Reservation> sameRoom = sameDayReservations.stream()
                    .filter(other -> Objects.equals(other.getRoom().getId(), roomId))
                    .toList();
            type = reservation.conflictType(sameRoom);
        }
        return type;
    }

    // A5. 승인 대기 건만 같은 날 예약들을 읽어 겹침을 계산한다. 처리한 관리자 이름도 트랜잭션 안에서 읽는다
    public AdminReservationDetailResponse getDetail(Long id) {
        Reservation reservation = reservationRepository.findWithSlotsById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND_FOR_ADMIN));
        List<Reservation> sameDayReservations = List.of();
        if (reservation.getStatus() == ReservationStatus.PENDING) {
            sameDayReservations = reservationRepository.findAllByRoomAndReservationDateAndStatusIn(
                    reservation.getRoom(), reservation.getReservationDate(), CONFLICT_TARGETS);
        }
        return AdminReservationDetailResponse.of(reservation, sameDayReservations, LocalDateTime.now(clock));
    }
}
