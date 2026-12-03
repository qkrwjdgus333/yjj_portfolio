package com.hkcmc.yeonjije_reservation.admin.application;

import java.io.Serializable;

import com.hkcmc.yeonjije_reservation.admin.domain.Admin;

// 세션에 담는 로그인 관리자 정보 (A1·A2 응답과 같은 모양). 세션 저장을 위해 Serializable
public record LoginAdmin(Long id, String loginId, String name) implements Serializable {

    public static LoginAdmin from(Admin admin) {
        return new LoginAdmin(admin.getId(), admin.getLoginId(), admin.getName());
    }
}
