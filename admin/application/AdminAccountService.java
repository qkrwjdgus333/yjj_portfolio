package com.hkcmc.yeonjije_reservation.admin.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.admin.domain.AdminRepository;

import lombok.RequiredArgsConstructor;

// 세션에 담긴 관리자가 지금도 유효한지. 관리자는 SQL로 삭제하므로 세션을 직접 끊을 수 없어 요청마다 확인한다
@Service
@RequiredArgsConstructor
public class AdminAccountService {

    private final AdminRepository adminRepository;

    @Transactional(readOnly = true)
    public boolean isActive(Long adminId) {
        return adminRepository.existsByIdAndDeletedAtIsNull(adminId);
    }
}
