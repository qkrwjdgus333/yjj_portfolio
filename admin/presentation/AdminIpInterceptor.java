package com.hkcmc.yeonjije_reservation.admin.presentation;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.global.ratelimit.CompanyIpRanges;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

// 관리자 API(로그인 포함)는 정해 둔 IP(회사)에서만 쓸 수 있다. 아니면 403 ADMIN_IP_NOT_ALLOWED
// - 로그인 확인보다 먼저 건다: 밖에서는 로그인 시도 자체를 못 하게
// - 목록이 비면 전부 막는다 (설정을 빠뜨려 밖에 열리는 것보다 낫다)
// - 서버 자신(127.0.0.1, ::1)은 항상 허용: 원격 데스크톱으로 서버에 들어가 https://localhost:8443/admin 으로 여는 비상 통로
//   서버가 받은 IP로 연 접속(접속 IP == 받은 IP)도 서버 자신이다. 받는 IP를 지정하면(YJJ_SERVER_ADDRESS) localhost로는
//   열리지 않고, 서버에서 https://(서버 IP):8443 으로 열면 Windows가 서버 IP를 출발지로 쓰기 때문
//   같은 서버에 프록시를 두고 이 앱으로 넘기면 모든 요청이 서버 자신으로 보이므로, 그때는 이 허용을 다시 본다
// - 화면 파일(/admin)은 막지 않는다: 정보는 전부 API에서 나오고, 화면에서 로그인하면 이 문구가 보인다
// 접속한 IP 그대로 본다 (운영은 X-Forwarded-For를 믿지 않는다)
@Slf4j
public class AdminIpInterceptor implements HandlerInterceptor {

    static final List<String> SERVER_ITSELF = List.of("127.0.0.0/8", "::1/128");

    private final CompanyIpRanges allowed;

    // 값이 틀리면(호스트 이름, 틀린 범위) 서버가 시작하지 않는다
    public AdminIpInterceptor(List<String> allowedIps) {
        List<String> entries = new ArrayList<>(SERVER_ITSELF);
        entries.addAll(allowedIps);
        this.allowed = CompanyIpRanges.parse(entries, "관리자 허용 IP 목록(app.admin.allowed-ips, 환경 변수 YJJ_ADMIN_ALLOWED_IPS)");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String remoteAddr = request.getRemoteAddr();
        if (CorsUtils.isPreFlightRequest(request) || allowed.contains(remoteAddr)
                || (remoteAddr != null && remoteAddr.equals(request.getLocalAddr()))) {
            return true;
        }
        // 막힌 IP를 남긴다: 배포 후 직원 PC가 어떤 IP로 보이는지 확인할 때도 쓴다 (README "배포 후 확인")
        log.warn("관리자 접근 차단 - 허용되지 않은 IP: ip={}, path={}", remoteAddr, request.getRequestURI());
        throw new BusinessException(ErrorCode.ADMIN_IP_NOT_ALLOWED);
    }
}
