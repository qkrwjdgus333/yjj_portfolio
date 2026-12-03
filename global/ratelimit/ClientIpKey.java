package com.hkcmc.yeonjije_reservation.global.ratelimit;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HexFormat;

// 요청 제한에서 "같은 사용자"로 셀 키
// IPv4는 주소 그대로, IPv6는 앞 64비트(/64)로 묶는다: 집·회사 회선 하나가 /64 하나를 받아서
// 주소 하나씩 세면 한 사람이 끝없이 다른 주소로 보내며 제한을 피하고 카운터만 늘릴 수 있다
public final class ClientIpKey {

    private static final int IPV6_PREFIX_BYTES = 8;

    private ClientIpKey() {
    }

    public static String of(String ip) {
        if (ip == null || !ip.contains(":")) {
            return ip;
        }
        try {
            // 링크 로컬 주소의 "%eth0" 같은 영역 표시는 뗀다. 글자 그대로의 IP라 DNS를 조회하지 않는다
            byte[] address = InetAddress.getByName(ip.replaceFirst("%.*$", "")).getAddress();
            if (address.length == 4) {
                return InetAddress.getByAddress(address).getHostAddress(); // "::ffff:1.2.3.4" 같은 IPv4 주소
            }
            byte[] prefix = new byte[IPV6_PREFIX_BYTES];
            System.arraycopy(address, 0, prefix, 0, IPV6_PREFIX_BYTES);
            return HexFormat.of().formatHex(prefix) + "/64";
        } catch (UnknownHostException e) {
            return ip; // 요청 주소는 늘 IP라 생기지 않지만, 생겨도 그 글자 그대로 센다
        }
    }
}
