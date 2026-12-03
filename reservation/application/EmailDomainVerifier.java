package com.hkcmc.yeonjije_reservation.reservation.application;

import java.util.Locale;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.hkcmc.yeonjije_reservation.reservation.application.MailDomainLookup.MailDomainStatus;

// 신청 이메일의 도메인이 메일을 받을 수 있는지 본다 (app.email-domain-check)
// 받을 수 없다고 확실할 때만 막고, 알 수 없으면 통과시킨다
@Component
public class EmailDomainVerifier {

    // 도메인 하나에 수십 바이트라 1만 개여도 1MB 안쪽
    static final long MAX_DOMAINS = 10_000;

    private final EmailDomainCheckProperties properties;
    private final MailDomainLookup lookup;
    private final Cache<String, MailDomainStatus> cache;

    public EmailDomainVerifier(EmailDomainCheckProperties properties, MailDomainLookup lookup) {
        this.properties = properties;
        this.lookup = lookup;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(properties.cacheTtl())
                .maximumSize(MAX_DOMAINS)
                .build();
    }

    // 꺼져 있으면 늘 true
    // DNS 조회(최대 timeout)는 캐시 계산 함수 밖에서 한다: 안에서 기다리면 같은 칸의 다른 도메인 갱신까지 멈출 수 있어서
    // (같은 도메인을 동시에 물으면 두 번 조회될 수 있지만 결과는 같다)
    public boolean canReceiveMail(String email) {
        boolean result = true;
        if (properties.enabled()) {
            String domain = domainOf(email);
            MailDomainStatus status = cache.getIfPresent(domain);
            if (status == null) {
                status = lookup.lookup(domain);
                // 알 수 없음은 기억하지 않는다 (DNS가 잠깐 느렸던 결과가 남지 않게)
                if (status != MailDomainStatus.UNKNOWN) {
                    cache.put(domain, status);
                }
            }
            result = status != MailDomainStatus.NO_MAIL;
        }
        return result;
    }

    // a@Naver.COM → naver.com (DNS 이름은 대소문자를 가리지 않는다)
    static String domainOf(String email) {
        return email.substring(email.lastIndexOf('@') + 1).strip().toLowerCase(Locale.ROOT);
    }
}
