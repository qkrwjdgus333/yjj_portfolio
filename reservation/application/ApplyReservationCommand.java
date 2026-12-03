package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

// 형식 검증(400)을 통과한 신청 내용. 업무 규칙(422, 409)은 서비스·도메인에서 검사한다
public record ApplyReservationCommand(
        UUID idempotencyKey,
        LocalDate date,
        List<LocalTime> slots,
        String name,
        String organization,
        String position,
        String phone,
        String email,
        String purpose,
        boolean infoPublic,
        boolean privacyAgreed) {
}
