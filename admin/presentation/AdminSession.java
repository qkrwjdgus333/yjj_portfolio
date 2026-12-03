package com.hkcmc.yeonjije_reservation.admin.presentation;

import java.util.Optional;

import com.hkcmc.yeonjije_reservation.admin.application.LoginAdmin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

// 관리자 세션(쿠키 YJJSESSIONID) 다루기. 세션에는 LoginAdmin 하나만 담는다
public final class AdminSession {

    static final String LOGIN_ADMIN = "LOGIN_ADMIN";

    private AdminSession() {
    }

    // 로그인 성공: 기존 세션을 버리고 새 세션을 만든다 (로그인 전 세션 ID를 그대로 쓰는 세션 고정 공격 방지)
    public static void start(HttpServletRequest request, LoginAdmin admin) {
        HttpSession old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        request.getSession(true).setAttribute(LOGIN_ADMIN, admin);
    }

    // 로그인한 관리자. 세션이 없거나 만료됐으면 empty (세션을 새로 만들지 않는다)
    public static Optional<LoginAdmin> find(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Optional<LoginAdmin> admin = Optional.empty();
        if (session != null && session.getAttribute(LOGIN_ADMIN) instanceof LoginAdmin loginAdmin) {
            admin = Optional.of(loginAdmin);
        }
        return admin;
    }

    // 로그아웃: 세션이 있으면 끝낸다
    public static void end(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
