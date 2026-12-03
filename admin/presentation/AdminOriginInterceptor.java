package com.hkcmc.yeonjije_reservation.admin.presentation;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.web.servlet.HandlerInterceptor;

import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.global.error.LogText;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

// 관리자 API의 쓰기 요청(GET 외)은 이 서버의 화면에서 보낸 것만 받는다. 아니면 403 ADMIN_ORIGIN_NOT_ALLOWED
// 같은 회사 도메인의 다른 사이트(예: 같은 호스트 443의 홈페이지)는 same-site라 SameSite=Strict 쿠키도 붙는다
// 그곳에 XSS가 있으면 자동 제출 폼으로 본문 없는 승인 요청을 보낼 수 있어서, 브라우저가 붙이는 Origin으로 막는다
// - Origin이 없으면 통과: 브라우저는 POST에 항상 Origin을 붙인다. 없으면 curl 같은 도구라 관리자 쿠키가 따라오지 않는다
// - 개발 PC는 CORS로 연 주소(app.cors.allowed-origins)도 받는다
@Slf4j
public class AdminOriginInterceptor implements HandlerInterceptor {

    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final Set<String> extraOrigins;

    public AdminOriginInterceptor(List<String> extraOrigins) {
        this.extraOrigins = extraOrigins.stream()
                .map(String::strip)
                .filter(origin -> !origin.isEmpty())
                .map(origin -> origin.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String origin = request.getHeader("Origin");
        if (READ_METHODS.contains(request.getMethod()) || origin == null) {
            return true;
        }
        String normalized = origin.strip().toLowerCase(Locale.ROOT);
        if (normalized.equals(ownOrigin(request)) || extraOrigins.contains(normalized)) {
            return true;
        }
        log.warn("관리자 요청 차단 - 다른 주소에서 보낸 요청: origin={}, path={}", LogText.clean(origin), request.getRequestURI());
        throw new BusinessException(ErrorCode.ADMIN_ORIGIN_NOT_ALLOWED);
    }

    // 요청을 받은 주소(https://www.example.com:8443). 기본 포트(https 443, http 80)는 브라우저가 Origin에서 빼므로 같이 뺀다
    private static String ownOrigin(HttpServletRequest request) {
        String scheme = request.getScheme().toLowerCase(Locale.ROOT);
        int port = request.getServerPort();
        boolean defaultPort = ("https".equals(scheme) && port == 443) || ("http".equals(scheme) && port == 80);
        return scheme + "://" + request.getServerName().toLowerCase(Locale.ROOT) + (defaultPort ? "" : ":" + port);
    }
}
