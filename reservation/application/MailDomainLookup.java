package com.hkcmc.yeonjije_reservation.reservation.application;

// 이메일 도메인이 메일을 받을 수 있는지 DNS(MX)로 알아본다. 실제 조회는 infra(DnsMailDomainLookup), 테스트는 가짜로 바꿔 넣는다
public interface MailDomainLookup {

    MailDomainStatus lookup(String domain);

    enum MailDomainStatus {
        // MX가 있다
        ACCEPTS_MAIL,
        // 도메인이 없거나(NXDOMAIN), MX가 없거나, "메일 안 받음" 표시(null MX, MX 0 .)만 있다
        NO_MAIL,
        // 시간 초과·DNS 오류 등으로 알 수 없다 → 통과시킨다 (진짜 사용자가 막히지 않게)
        UNKNOWN
    }
}
