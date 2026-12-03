package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.calendar.domain.ReservableDatePolicy;
import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.reservation.domain.Applicant;
import com.hkcmc.yeonjije_reservation.reservation.domain.ConflictType;
import com.hkcmc.yeonjije_reservation.reservation.domain.PhoneNumber;
import com.hkcmc.yeonjije_reservation.reservation.domain.PrivacyConsent;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationCode;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationCreated;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationTime;
import com.hkcmc.yeonjije_reservation.room.domain.MeetingRoom;
import com.hkcmc.yeonjije_reservation.room.domain.MeetingRoomRepository;

import lombok.RequiredArgsConstructor;

// 예약 신청 한 번(트랜잭션 하나). UNIQUE 위반 재시도는 바깥 ReservationApplyService가 맡는다
@Component
@RequiredArgsConstructor
public class ReservationApplyTransaction {

    private final ReservationRepository reservationRepository;
    private final MeetingRoomRepository meetingRoomRepository;
    private final ReservableDatePolicy reservableDatePolicy;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    // 이미 같은 키로 신청됐으면 그 예약을 그대로 돌려준다 (Body는 보지 않고, 이벤트도 다시 내지 않는다)
    // clientIp: 신청 로그에만 남긴다 (DB에는 저장하지 않는다)
    @Transactional
    public ReservationAppliedResponse apply(ApplyReservationCommand command, String clientIp) {
        return reservationRepository.findByIdempotencyKey(command.idempotencyKey().toString())
                .map(ReservationAppliedResponse::from)
                .orElseGet(() -> create(command, clientIp));
    }

    @Transactional(readOnly = true)
    public Optional<ReservationAppliedResponse> findByIdempotencyKey(UUID idempotencyKey) {
        return reservationRepository.findByIdempotencyKey(idempotencyKey.toString())
                .map(ReservationAppliedResponse::from);
    }

    // 검사 순서(명세 U3): 동의 → 슬롯 → 지난 시간 → 신청 기간(3개월) → 예약 가능일 → 승인 완료와 겹침
    private ReservationAppliedResponse create(ApplyReservationCommand command, String clientIp) {
        LocalDateTime now = LocalDateTime.now(clock);
        PrivacyConsent consent = PrivacyConsent.agree(command.privacyAgreed(), now);
        ReservationTime time = ReservationTime.forNewReservation(command.date(), command.slots(), now);
        reservableDatePolicy.validate(command.date());
        Applicant applicant = Applicant.of(command.name(), command.organization(), command.position(),
                PhoneNumber.of(command.phone()), command.email());
        MeetingRoom room = meetingRoomRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new IllegalStateException("회의실 초기 데이터(Flyway V2)가 없습니다."));
        validateNoApprovedConflict(room, time);

        Reservation reservation = Reservation.apply(room, time, applicant, command.purpose(), command.infoPublic(), consent,
                ReservationCode.random(now.toLocalDate()), command.idempotencyKey());

        // 예약번호·멱등 키 UNIQUE 위반을 커밋 때가 아니라 여기서 바로 드러낸다
        reservationRepository.saveAndFlush(reservation);
        eventPublisher.publishEvent(new ReservationCreated(reservation.getId()));
        ReservationStatusLog.created(reservation.getId(), clientIp);
        return ReservationAppliedResponse.from(reservation);
    }

    // 승인 대기끼리는 겹쳐도 접수한다 (관리자가 고른다). 승인 완료와 겹치면 409
    // 겹침 규칙은 승인(A6)·관리자 화면과 같은 Reservation.conflictTypeOf를 쓴다
    private void validateNoApprovedConflict(MeetingRoom room, ReservationTime time) {
        List<Reservation> approved = reservationRepository.findAllByRoomAndReservationDateAndStatus(
                room, time.date(), ReservationStatus.APPROVED);
        if (Reservation.conflictTypeOf(time, approved) == ConflictType.APPROVED) {
            throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        }
    }

}
