package com.hkcmc.yeonjije_reservation.admin.application;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.hkcmc.yeonjije_reservation.admin.domain.AdminRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 서버 시작 때 남은 관리자 수를 로그로 남긴다
// 관리자는 SQL로 지우므로 마지막 관리자를 지워도 막는 곳이 없고, 0명이면 승인 요청 메일이 아무에게도 가지 않는다
// 경고만 하고 서버는 계속 띄운다 (첫 설치 때는 서버가 떠서 admin 테이블이 생긴 뒤에야 관리자를 넣으므로 0명이 정상)
// ApplicationReadyEvent 리스너에서 예외가 나가면 Spring Boot가 서버를 종료시킨다 → 여기서 막는다
@Slf4j
@Component
@RequiredArgsConstructor
public class ActiveAdminStartupCheck {

    private final AdminRepository adminRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void warnIfFewAdmins() {
        long count;
        try {
            count = adminRepository.countByDeletedAtIsNull();
        } catch (RuntimeException e) {
            log.error("서버 시작 때 관리자 수 확인 실패 - 서버는 계속 동작: error={}", e.getClass().getName());
            return;
        }
        if (count == 0) {
            log.warn("관리자가 0명입니다: 예약 신청이 들어와도 승인 요청 메일을 받을 사람이 없고 승인할 수도 없습니다"
                    + " (README \"관리자 계정 추가·삭제\")");
        } else if (count == 1) {
            log.warn("관리자가 1명입니다: 부재 시 승인할 사람이 없습니다. 2명 이상을 권장합니다 (README \"관리자 계정 추가·삭제\")");
        } else {
            log.info("관리자 {}명 (승인 요청 메일을 받는 사람)", count);
        }
    }
}
