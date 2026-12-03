package com.hkcmc.yeonjije_reservation.global.ratelimit;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// IP당 요청 제한 (명세 1-3)
// maxRequests: 개인정보 조회·취소(U4~U6) 합산. 기본 1분 20회
// slotReservationMaxRequests: 예약된 시간 상세(U7)만 따로. 기본 1분 60회 (팝업에서 여러 칸을 눌러 보는 건 정상 사용)
// window: 위 둘의 창. 기본 1분
// applyMaxRequests·applyWindow: 신청(U3)만 따로. 기본 10분 5건 (승인 대기 도배·관리자 메일 폭탄 방지)
// applyBurstMaxRequests·applyBurstWindow: 신청을 연달아 보내는 것 제한. 기본 1초 1건. 회사 IP도 같다 (사람은 1초에 두 번 신청하지 않는다)
// applyDailyMaxRequests·applyDailyCompanyMaxRequests·applyDailyWindow: 신청 하루 한도. 기본 24시간에 외부 IP 3건, 회사 IP 20건
//   회사 IP 한도는 companyMultiplier로 곱하지 않고 따로 정한다 (곱하면 30건이라 사무실 사용량에 맞춰 따로 둔다)
// companyIps: 회사 공인 IP·범위 목록 (환경 변수 RATE_LIMIT_COMPANY_IPS, 쉼표로 구분). 비어 있으면 없음
// companyMultiplier: 회사 IP는 위 한도에 이 배수를 곱해 쓴다. 기본 10배
// adminLoginMaxRequests: 관리자 로그인(A1)만 따로, window 안에서. 기본 1분 10회. 회사 IP 배수는 곱하지 않는다
//   (관리자는 원래 회사 IP에서만 들어오므로 배수를 곱하면 제한이 없는 것과 같다. 아이디별 5회 잠금과 별개로 IP 하나의 대입 속도를 막는다)
// 값이 빠지면 int는 0이 되어 모든 요청이 429가 된다 → 잘못된 설정이면 서버가 아예 시작하지 않게 검증한다
@Validated
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        @Positive int maxRequests,
        @Positive int slotReservationMaxRequests,
        @NotNull Duration window,
        @Positive int applyMaxRequests,
        @NotNull Duration applyWindow,
        @Positive int applyBurstMaxRequests,
        @NotNull Duration applyBurstWindow,
        @Positive int applyDailyMaxRequests,
        @Positive int applyDailyCompanyMaxRequests,
        @NotNull Duration applyDailyWindow,
        @DefaultValue List<String> companyIps,
        @Positive int companyMultiplier,
        @Positive int adminLoginMaxRequests) {

    public CompanyIpRanges companyIpRanges() {
        return CompanyIpRanges.parse(companyIps);
    }
}
