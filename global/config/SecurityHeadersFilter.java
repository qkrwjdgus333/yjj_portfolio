package com.hkcmc.yeonjije_reservation.global.config;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 모든 응답(API, 화면 파일, 오류)에 브라우저 보안 헤더를 붙인다
// - nosniff: 파일 종류를 브라우저가 멋대로 짐작하지 않게 (JSON·텍스트를 스크립트로 실행하지 않게)
// - DENY: 다른 사이트가 이 화면을 iframe에 넣어 클릭을 유도하지 못하게
// - strict-origin-when-cross-origin: 다른 사이트로 나갈 때 주소의 경로(예약 id 등)는 보내지 않고 도메인만
// - API 응답은 전부 no-store: 신청 결과(예약번호·성함), 관리자 정보처럼 개인정보가 든 응답이 브라우저·중간 캐시에 남지 않게
//   (API마다 따로 붙이면 새 API에서 빠뜨리기 쉬워서 여기서 한 번에. 화면 파일 캐시는 FrontendResourceConfig가 정한다)
//   경로는 컨트롤러 연결과 같은 기준(%xx를 풀고 ;뒤를 뺀 주소)으로 본다. 받은 주소 그대로 비교하면 "/api;x/…"가 빠진다
// 다른 필터보다 먼저 돈다: 앞에서 바로 응답하는 필터(RequestSizeLimitFilter의 413)에도 헤더가 붙게
// - HSTS: 켜면 브라우저가 1년 동안 이 주소를 https로만 연다. 인증서에 문제가 생기면 사용자가 우회할 수 없어서,
//   HTTPS가 안정된 뒤에 켠다 (app.security.hsts-enabled, 운영 YJJ_HSTS_ENABLED). https 요청에만 붙인다
// - CSP: 화면이 이 서버의 파일(스크립트·스타일·폰트)과 이 서버의 API만 쓰게 한다 (폰트도 빌드에 들어 있어 외부 요청 없음)
//   img-src data:는 빌드 때 코드 안에 들어가는 작은 아이콘 때문
//   처음엔 Report-Only(막지 않고 브라우저 콘솔에 위반만 표시)로 낸다. 콘솔에 위반이 없으면 적용으로 바꾼다
//   (app.security.csp-enforce, 운영 YJJ_CSP_ENFORCE)
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    static final String HSTS = "max-age=31536000";
    static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; "
            + "font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; "
            + "frame-ancestors 'none'";

    private static final UrlPathHelper PATHS = new UrlPathHelper();

    private final boolean hstsEnabled;
    private final boolean cspEnforce;

    public SecurityHeadersFilter(@Value("${app.security.hsts-enabled:false}") boolean hstsEnabled,
            @Value("${app.security.csp-enforce:false}") boolean cspEnforce) {
        this.hstsEnabled = hstsEnabled;
        this.cspEnforce = cspEnforce;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        if (PATHS.getPathWithinApplication(request).startsWith("/api/")) {
            response.setHeader("Cache-Control", "no-store");
        }
        response.setHeader(cspEnforce ? "Content-Security-Policy" : "Content-Security-Policy-Report-Only", CSP);
        if (hstsEnabled && request.isSecure()) {
            response.setHeader("Strict-Transport-Security", HSTS);
        }
        chain.doFilter(request, response);
    }

    // 오류 화면으로 넘어간 응답에도 붙인다
    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }
}
