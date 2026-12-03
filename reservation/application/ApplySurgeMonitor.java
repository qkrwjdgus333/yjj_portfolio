package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 신청 급증 감시: 최근 1시간 새 신청 수가 기준 이상이면 WARN 로그만 남긴다 (막지 않음). 스케줄러가 매시 정각에 부른다
// IP를 매번 바꿔 오는 봇은 IP 요청 제한으로 못 막아서, 접수 메일이 쏟아지는 걸 알아채려고 둔다
// 관리자 메일 알림은 새 알림 종류(DB enum)가 필요해서 Flyway 도입 뒤에 붙인다
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplySurgeMonitor {

    static final Duration PERIOD = Duration.ofHours(1);

    private final ReservationRepository reservationRepository;
    private final ReservationLimitProperties limitProperties;
    private final Clock clock;

    // 최근 1시간 새 신청 수를 돌려준다 (상태와 상관없이, 같은 키 재요청은 새로 저장되지 않으므로 세지 않음)
    @Transactional(readOnly = true)
    public long check() {
        long created = reservationRepository.countByCreatedAtGreaterThanEqual(LocalDateTime.now(clock).minus(PERIOD));
        if (created >= limitProperties.surgeWarnPerHour()) {
            log.warn("신청 급증: 최근 1시간 새 신청 {}건 (기준 {}건) - 도배인지 관리자 목록·notification_log를 확인하세요",
                    created, limitProperties.surgeWarnPerHour());
        }
        return created;
    }
}
