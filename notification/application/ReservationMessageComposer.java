package com.hkcmc.yeonjije_reservation.notification.application;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.admin.domain.Admin;
import com.hkcmc.yeonjije_reservation.admin.domain.AdminRepository;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationChannel;
import com.hkcmc.yeonjije_reservation.notification.domain.NotificationType;
import com.hkcmc.yeonjije_reservation.reservation.domain.Applicant;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 예약 이벤트 → 보낼 알림 목록 (받는 사람마다 1건). 예약·회의실 이름은 이 트랜잭션 안에서 읽는다
// 문구는 화면 N 프레임 기준으로 다듬을 수 있게 이곳 한 군데에만 둔다
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationMessageComposer {

    private static final String SUBJECT_PREFIX = "[연지재] ";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd(E)", Locale.KOREAN);

    private final ReservationRepository reservationRepository;
    private final AdminRepository adminRepository;

    // 신청 즉시: 관리자 전원에게 승인 요청 + 신청자에게 접수 확인
    // 관리자 메일에는 연락처·이메일을 넣지 않는다 (점검 7 M1): DB는 1년 뒤 파기되지만 메일함 사본은 남기 때문. 관리자 페이지에서 본다
    public List<Notification> created(Long reservationId) {
        Reservation reservation = load(reservationId);
        Applicant applicant = reservation.getApplicant();
        List<Notification> notifications = new ArrayList<>();

        String adminBody = """
                새 예약 신청이 들어왔습니다. 관리자 페이지에서 승인 또는 거절해 주세요.

                예약번호: %s
                일시: %s
                신청자: %s
                예약 목적: %s

                연락처·이메일은 관리자 페이지에서 확인해 주세요.
                """.formatted(reservation.getReservationCode(), when(reservation), applicantLine(applicant),
                reservation.getPurpose());
        List<Admin> admins = adminRepository.findAllByDeletedAtIsNull();
        // 관리자가 0명이면 보낼 곳이 없어 NOTIFICATION_LOG에도 남지 않는다 → 로그로 드러낸다 (마지막 관리자를 지운 경우 등)
        if (admins.isEmpty()) {
            log.warn("승인 요청을 받을 관리자가 없어 보내지 않음: reservation_id={}", reservationId);
        }
        for (Admin admin : admins) {
            notifications.add(email(reservation, NotificationType.ADMIN_REQUEST, admin.getEmail(),
                    "새 예약 승인 요청 (" + reservation.getReservationCode() + ")", adminBody));
        }

        String applicantBody = """
                %s 님, 예약 신청이 접수되었습니다.
                관리자가 확인한 뒤 승인 결과를 이메일로 안내해 드립니다.

                예약번호: %s
                장소: %s
                일시: %s
                상태: 승인 대기
                """.formatted(applicant.getName(), reservation.getReservationCode(), reservation.getRoom().getName(),
                when(reservation));
        notifications.add(email(reservation, NotificationType.RECEIVED, applicant.getEmail(),
                "예약 신청이 접수되었습니다", applicantBody));
        return notifications;
    }

    // 승인 시: 신청자에게 예약 확정
    // 보내기 직전에 아직 승인 완료인지 다시 본다 (점검 4 M1)
    // 승인 직후 거절하면 두 메일 작업이 다른 스레드에서 따로 돌아, 확정 메일이 확정 취소 메일보다 늦게 나갈 수 있다
    // 그 사이 거절·취소됐으면 확정 메일은 보내지 않는다 (신청자가 마지막에 받는 메일이 "확정"이 되지 않게)
    public List<Notification> approved(Long reservationId) {
        Reservation reservation = load(reservationId);
        if (reservation.getStatus() != ReservationStatus.APPROVED) {
            log.info("확정 메일 건너뜀 - 이미 승인 완료가 아님: reservation_id={}, status={}", reservationId,
                    reservation.getStatus());
            return List.of();
        }
        Applicant applicant = reservation.getApplicant();
        String body = """
                %s 님, 예약이 확정되었습니다.

                예약번호: %s
                장소: %s
                일시: %s
                """.formatted(applicant.getName(), reservation.getReservationCode(), reservation.getRoom().getName(),
                when(reservation));
        return List.of(email(reservation, NotificationType.APPROVED, applicant.getEmail(), "예약이 확정되었습니다", body));
    }

    // 거절 시: 신청자에게 거절 사유 (승인 완료였던 예약이면 확정 예약 취소 안내)
    // wasApproved: 승인 완료였던 예약을 관리자가 거절함. 이미 확정 메일을 받았으니 "거절"이 아니라 "확정 예약 취소"로 알린다
    // 알림 종류는 그대로 REJECTED (새 enum 값을 만들면 기존 DB의 CHECK 제약 때문에 알림 로그 저장이 실패한다)
    public List<Notification> rejected(Long reservationId, boolean wasApproved) {
        Reservation reservation = load(reservationId);
        Applicant applicant = reservation.getApplicant();
        if (wasApproved) {
            String body = """
                    %s 님, 확정되었던 예약이 부득이하게 취소되었습니다.

                    예약번호: %s
                    일시: %s
                    취소 사유: %s

                    불편을 드려 죄송합니다. 다른 날짜나 시간으로 다시 신청해 주세요.
                    """.formatted(applicant.getName(), reservation.getReservationCode(), when(reservation),
                    reservation.getRejectReason());
            return List.of(email(reservation, NotificationType.REJECTED, applicant.getEmail(), "확정된 예약이 취소되었습니다",
                    body));
        }
        String body = """
                %s 님, 아쉽게도 예약이 승인되지 않았습니다.

                예약번호: %s
                일시: %s
                거절 사유: %s
                """.formatted(applicant.getName(), reservation.getReservationCode(), when(reservation),
                reservation.getRejectReason());
        return List.of(email(reservation, NotificationType.REJECTED, applicant.getEmail(), "예약이 거절되었습니다", body));
    }

    private Reservation load(Long reservationId) {
        return reservationRepository.findWithSlotsById(reservationId)
                .orElseThrow(() -> new IllegalStateException("알림 대상 예약이 없습니다: " + reservationId));
    }

    // "2026-11-19(목) 10:00~11:00, 15:00~15:30"
    private static String when(Reservation reservation) {
        return DATE_FORMAT.format(reservation.getReservationDate()) + " "
                + String.join(", ", reservation.getTime().slots().toRanges());
    }

    // "김철수 / 현대건설 과장"
    private static String applicantLine(Applicant applicant) {
        return applicant.getName() + " / " + applicant.getOrganization() + " " + applicant.getPosition();
    }

    private static Notification email(Reservation reservation, NotificationType type, String recipient, String subject,
            String body) {
        return new Notification(reservation.getId(), type, NotificationChannel.EMAIL, recipient, SUBJECT_PREFIX + subject,
                body);
    }
}
