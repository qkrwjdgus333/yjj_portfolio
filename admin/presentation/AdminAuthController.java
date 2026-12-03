package com.hkcmc.yeonjije_reservation.admin.presentation;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hkcmc.yeonjije_reservation.admin.application.AdminLoginService;
import com.hkcmc.yeonjije_reservation.admin.application.LoginAdmin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminLoginService adminLoginService;

    // A1. 로그인 → 세션 쿠키(YJJSESSIONID) 발급
    @PostMapping("/login")
    public LoginAdmin login(@Valid @RequestBody AdminLoginRequest request, HttpServletRequest httpRequest) {
        LoginAdmin admin = adminLoginService.login(request.loginId(), request.password());
        AdminSession.start(httpRequest, admin);
        return admin;
    }

    // A2. 로그인 상태 확인 (미로그인·만료면 인증 인터셉터가 401)
    @GetMapping("/me")
    public LoginAdmin me(LoginAdmin admin) {
        return admin;
    }

    // A3. 로그아웃. 이미 로그아웃 상태여도 204
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        AdminSession.end(httpRequest);
        return ResponseEntity.noContent().build();
    }
}
