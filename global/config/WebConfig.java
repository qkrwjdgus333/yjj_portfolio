package com.hkcmc.yeonjije_reservation.global.config;

import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.hkcmc.yeonjije_reservation.admin.application.AdminAccountService;
import com.hkcmc.yeonjije_reservation.admin.presentation.AdminAuthInterceptor;
import com.hkcmc.yeonjije_reservation.admin.presentation.AdminIpInterceptor;
import com.hkcmc.yeonjije_reservation.admin.presentation.AdminOriginInterceptor;
import com.hkcmc.yeonjije_reservation.admin.presentation.LoginAdminArgumentResolver;
import com.hkcmc.yeonjije_reservation.global.ratelimit.CompanyIpRanges;
import com.hkcmc.yeonjije_reservation.global.ratelimit.IpRateLimiter;
import com.hkcmc.yeonjije_reservation.global.ratelimit.RateLimitInterceptor;
import com.hkcmc.yeonjije_reservation.global.ratelimit.RateLimitProperties;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class WebConfig implements WebMvcConfigurer {

    // 프론트 주소. 개발 중엔 vite 프록시라 같은 출처지만, 프록시 없이 부를 때를 위해 열어 둔다 (local 프로필)
    // 운영은 화면과 API를 같은 주소에서 내므로 비워 둔다. 비면 CORS를 아예 등록하지 않아 다른 주소의 요청은 전부 막힌다
    @Value("${app.cors.allowed-origins:}")
    private String[] allowedOrigins;

    // 관리자 API를 회사 IP에서만 (운영만 켠다. 개발 PC·테스트는 끔). 목록은 쉼표로 구분한 IP·범위(CIDR)
    @Value("${app.admin.ip-restriction-enabled:false}")
    private boolean adminIpRestrictionEnabled;

    @Value("${app.admin.allowed-ips:}")
    private String[] adminAllowedIps;

    private final RateLimitProperties rateLimitProperties;
    private final Clock clock;
    private final AdminAccountService adminAccountService;

    // @WebMvcTest에는 Clock 빈이 없어서 시스템 시간 쓸것
    // AdminAccountService는 없으면 시작하지 않는다 (없을 때 검사를 건너뛰면 삭제된 관리자가 통과한다)
    public WebConfig(RateLimitProperties rateLimitProperties, ObjectProvider<Clock> clock,
            AdminAccountService adminAccountService) {
        this.rateLimitProperties = rateLimitProperties;
        this.clock = clock.getIfAvailable(Clock::systemUTC);
        this.adminAccountService = adminAccountService;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins.length == 0) {
            return;
        }
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "OPTIONS")
                .allowedHeaders("Content-Type", "Idempotency-Key")
                .exposedHeaders("Retry-After") // 429일 때 프론트가 읽을 수 있게
                .allowCredentials(true) // 관리자 세션 쿠키
                .maxAge(3600);
    }

    // 개인정보 조회·취소는 IP당 요청 수를 합산해서 제한한다. 회사 IP는 한도를 크게 쓴다 (IpRateLimiter)
    // 신청(U3)은 여기서 걸지 않는다: 같은 키 재요청을 세지 않으려고 신청 서비스가 직접 센다 (ApplyRateLimiter)
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        CompanyIpRanges companyIps = rateLimitProperties.companyIpRanges();
        IpRateLimiter rateLimiter = new IpRateLimiter(rateLimitProperties.maxRequests(), rateLimitProperties.window(),
                companyIps, rateLimitProperties.companyMultiplier(), clock);
        registry.addInterceptor(new RateLimitInterceptor(rateLimiter))
                .addPathPatterns("/api/reservations/lookup", "/api/reservations/*/detail", "/api/reservations/*/cancel");

        // 예약된 시간 상세는 로그인 없이 다른 이용자의 예약을 보여주므로 따로 센다
        IpRateLimiter slotReservationLimiter = new IpRateLimiter(rateLimitProperties.slotReservationMaxRequests(),
                rateLimitProperties.window(), companyIps, rateLimitProperties.companyMultiplier(), clock);
        registry.addInterceptor(new RateLimitInterceptor(slotReservationLimiter))
                .addPathPatterns("/api/slots/reservation");

        // 관리자 API는 회사 IP에서만 (로그인 포함). 로그인 확인보다 먼저 등록해서 먼저 돈다
        if (adminIpRestrictionEnabled) {
            registry.addInterceptor(new AdminIpInterceptor(List.of(adminAllowedIps)))
                    .addPathPatterns("/api/admin/**");
        }

        // 관리자 쓰기 요청은 이 서버의 화면(개발 PC는 CORS 주소 포함)에서 보낸 것만 (같은 도메인 다른 사이트의 요청 위조 방지)
        registry.addInterceptor(new AdminOriginInterceptor(List.of(allowedOrigins)))
                .addPathPatterns("/api/admin/**");

        // 관리자 로그인은 IP당 따로 센다. 회사 IP 배수를 곱하지 않는다 (관리자는 원래 회사 IP에서만 들어온다)
        // 아이디별 5회 잠금만으로는 아이디를 바꿔 가며 보내는 대입을 막지 못해서
        // IP·출처 검사 뒤에 둔다: 앞에 두면 다른 사이트가 직원 브라우저로 보낸 로그인 요청(403으로 막힘)까지 세어서
        // 사무실 IP 하나를 쓰는 관리자 전원의 로그인이 막힐 수 있다
        IpRateLimiter adminLoginLimiter = new IpRateLimiter(rateLimitProperties.adminLoginMaxRequests(),
                rateLimitProperties.window(), companyIps, 1, clock);
        registry.addInterceptor(new RateLimitInterceptor(adminLoginLimiter))
                .addPathPatterns("/api/admin/login");

        // 관리자 API는 로그인 필요. 로그인·로그아웃만 뺀다 (로그아웃은 이미 로그아웃 상태여도 204)
        registry.addInterceptor(new AdminAuthInterceptor(adminAccountService))
                .addPathPatterns("/api/admin/**")
                .excludePathPatterns("/api/admin/login", "/api/admin/logout");
    }

    // 관리자 컨트롤러 메서드의 LoginAdmin 파라미터에 세션의 로그인 관리자를 넣는다
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new LoginAdminArgumentResolver());
    }
}
