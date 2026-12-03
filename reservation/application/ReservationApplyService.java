package com.hkcmc.yeonjije_reservation.reservation.application;

import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;

import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.global.ratelimit.ApplyRateLimiter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// U3 예약 신청. UNIQUE 위반이 난 트랜잭션은 롤백되어 다시 쓸 수 없으므로, 재시도는 트랜잭션 밖인 여기서 한다
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationApplyService {

    static final int MAX_ATTEMPTS = 3;
    static final String CODE_CONSTRAINT = "UK_RESERVATION_CODE";
    static final String IDEMPOTENCY_KEY_CONSTRAINT = "UK_RESERVATION_IDEMPOTENCY_KEY";

    private final ReservationApplyTransaction transaction;
    private final ApplyRateLimiter applyRateLimiter;
    private final EmailDomainVerifier emailDomainVerifier;

    // U3 컨트롤러가 부른다. 순서: 같은 키로 이미 저장된 예약 → IP 요청 제한(429) → 이메일 도메인 MX 확인(422) → 신청
    // 같은 키 재요청(네트워크 재시도)은 정상 사용이라 어느 제한에도 세지 않고 처음과 같은 201을 돌려준다
    // 키를 바꿔 가며 보내는 요청은 새 신청이라 센다
    // 같은 연락처·이메일의 승인 대기 건수는 제한하지 않는다 (직원이 여러 날을 한꺼번에 신청한다)
    public ReservationAppliedResponse apply(ApplyReservationCommand command, String clientIp) {
        Optional<ReservationAppliedResponse> existing = transaction.findByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            applyRateLimiter.check(clientIp);
            validateEmailDomain(command, clientIp);
        } catch (BusinessException e) {
            // 처음 요청이 아직 처리 중일 때 같은 키로 다시 온 요청은 위 확인을 지나 새 신청으로 센다
            // 막혔을 때 그사이 처음 요청이 저장됐으면 실패 대신 그 예약을 돌려준다 (예약은 됐는데 실패 화면이 뜨지 않게)
            return transaction.findByIdempotencyKey(command.idempotencyKey()).orElseThrow(() -> e);
        }
        return applyWithRetry(command, clientIp);
    }

    // 요청 제한 없이 신청한다 (서비스·통합 테스트)
    public ReservationAppliedResponse apply(ApplyReservationCommand command) {
        return applyWithRetry(command, null);
    }

    // 이메일 도메인이 메일을 받지 않는 것이 확실하면 422 (도메인 없음·MX 없음·null MX). DNS 조회는 트랜잭션 밖에서 한다
    private void validateEmailDomain(ApplyReservationCommand command, String clientIp) {
        if (!emailDomainVerifier.canReceiveMail(command.email())) {
            log.warn("메일을 받을 수 없는 이메일 도메인으로 신청 거절: domain={}, ip={}",
                    EmailDomainVerifier.domainOf(command.email()), clientIp);
            throw new BusinessException(ErrorCode.INVALID_EMAIL_DOMAIN);
        }
    }

    // 예약번호 UNIQUE 위반·교착 상태는 MAX_ATTEMPTS번까지 다시 시도한다
    private ReservationAppliedResponse applyWithRetry(ApplyReservationCommand command, String clientIp) {
        ReservationAppliedResponse response = null;
        int attempt = 1;
        while (response == null) {
            try {
                response = transaction.apply(command, clientIp);
            } catch (DataIntegrityViolationException e) {
                if (isViolationOf(e, IDEMPOTENCY_KEY_CONSTRAINT)) {
                    // 같은 키 요청이 동시에 들어와 다른 쪽이 먼저 저장함 → 그 예약을 돌려준다
                    response = transaction.findByIdempotencyKey(command.idempotencyKey()).orElseThrow(() -> e);
                } else if (isViolationOf(e, CODE_CONSTRAINT) && attempt < MAX_ATTEMPTS) {
                    // 랜덤 예약번호가 다른 예약과 겹침 (100만 가지라 드묾) → 번호를 다시 뽑는다
                    log.warn("예약번호 중복으로 다시 시도: {}번째 시도 실패", attempt);
                    attempt++;
                } else if (isViolationOf(e, CODE_CONSTRAINT)) {
                    // 연달아 겹침 → 서버 오류(500)가 아니라 다시 시도하라고 알린다
                    log.warn("예약번호 중복이 {}번 이어져 신청을 멈춤", MAX_ATTEMPTS);
                    throw new BusinessException(ErrorCode.CONCURRENT_REQUEST);
                } else {
                    throw e;
                }
            } catch (PessimisticLockingFailureException e) {
                // 동시 신청끼리 교착 상태가 나면 MySQL이 한쪽을 끊는다 → 다시 시도, 그래도 안 되면 409 CONCURRENT_REQUEST
                if (attempt >= MAX_ATTEMPTS) {
                    throw e;
                }
                log.warn("예약 신청 잠금 충돌로 다시 시도: {}번째 시도 실패", attempt);
                attempt++;
            }
        }
        return response;
    }

    // MySQL 메시지: Duplicate entry '...' for key 'reservation.UK_RESERVATION_CODE'
    private static boolean isViolationOf(DataIntegrityViolationException e, String constraintName) {
        String message = e.getMostSpecificCause().getMessage();
        return message != null && message.contains(constraintName);
    }
}
