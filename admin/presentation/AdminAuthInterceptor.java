package com.hkcmc.yeonjije_reservation.admin.presentation;

import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import com.hkcmc.yeonjije_reservation.admin.application.AdminAccountService;
import com.hkcmc.yeonjije_reservation.admin.application.LoginAdmin;
import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

// 관리자 API는 로그인한 세션이 있어야 한다. 없거나 만료되면 401 UNAUTHORIZED (화면 A6 "접근 권한이 없습니다")
// 세션이 있어도 그사이 삭제된 관리자면 세션을 끝내고 401 (연락처·이메일이 담긴 목록·상세를 더 못 보게)
// 필터가 아니라 인터셉터라서 여기서 던진 예외가 공통 에러 형식으로 나간다
@RequiredArgsConstructor
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final AdminAccountService adminAccountService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 사전 요청(OPTIONS)에는 쿠키가 실리지 않으므로 검사하지 않는다 (막으면 브라우저 요청 자체가 실패)
        if (CorsUtils.isPreFlightRequest(request)) {
            return true;
        }
        LoginAdmin admin = AdminSession.find(request)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        if (!adminAccountService.isActive(admin.id())) {
            AdminSession.end(request);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return true;
    }
}
