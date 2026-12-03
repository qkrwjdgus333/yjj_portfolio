package com.hkcmc.yeonjije_reservation.reservation.application;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

import io.micrometer.core.instrument.Metrics;
import lombok.extern.slf4j.Slf4j;

// 예약 상태가 바뀐 기록을 남긴다: 누가, 무엇에서 무엇으로 (점검 4 M3)
// 승인 완료를 거절하면 예약의 처리자(processed_by)가 거절한 관리자로 덮이므로, 누가 승인했는지는 이 로그로 확인한다
// - 커밋된 뒤에만 남긴다: 실패해서 되돌린 변경이 기록되지 않게
// - 처리자는 관리자 id만 남긴다 (이름·연락처 같은 개인정보는 남기지 않는다)
// 같은 때 모니터링 지표(/actuator/prometheus)도 센다: 신청 수, 상태 변경 수(바뀐 상태·누가). 관리자 id는 지표에 넣지 않는다
@Slf4j
final class ReservationStatusLog {

    static final String APPLICANT = "applicant";
    static final String SYSTEM = "system";

    static final String APPLIED_METRIC = "yjj.reservation.applied";
    static final String STATUS_CHANGES_METRIC = "yjj.reservation.status.changes";

    private ReservationStatusLog() {
    }

    static String admin(Long adminId) {
        return "admin:" + adminId;
    }

    // 새 신청 (같은 키 재요청은 새로 저장되지 않으므로 부르지 않는다)
    // 신청한 IP를 같이 남긴다 (봇 신청 추적용). IP는 로그에만 남기고 DB에는 저장하지 않는다 (개인정보 범위를 늘리지 않게)
    static void created(Long reservationId, String clientIp) {
        runAfterCommit(() -> {
            log.info("예약 신청: reservation_id={}, ip={}", reservationId, clientIp);
            Metrics.counter(APPLIED_METRIC).increment();
        });
    }

    static void afterCommit(Long reservationId, ReservationStatus from, ReservationStatus to, String by) {
        runAfterCommit(() -> {
            log.info("예약 상태 변경: reservation_id={}, {} → {}, by={}", reservationId, from, to, by);
            Metrics.counter(STATUS_CHANGES_METRIC, "to", to.name(), "by", kind(by)).increment();
        });
    }

    // admin:7 → admin (관리자마다 지표가 따로 생기지 않게)
    private static String kind(String by) {
        int colon = by.indexOf(':');
        return colon < 0 ? by : by.substring(0, colon);
    }

    // 트랜잭션 안이면 커밋 뒤에, 밖이면(단위 테스트 등) 바로 남긴다
    private static void runAfterCommit(Runnable write) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            write.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                write.run();
            }
        });
    }
}
