package com.hkcmc.yeonjije_reservation.admin.presentation;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.hkcmc.yeonjije_reservation.admin.application.LoginAdmin;
import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;

// 관리자 컨트롤러 메서드에 LoginAdmin 파라미터를 적으면 세션의 로그인 관리자를 넣어 준다
public class LoginAdminArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return LoginAdmin.class.equals(parameter.getParameterType());
    }

    // 인증 인터셉터를 거친 요청이라 보통 항상 있다. 인터셉터 경로 밖에서 쓰면 401
    @Override
    public LoginAdmin resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        return AdminSession.find(request).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }
}
