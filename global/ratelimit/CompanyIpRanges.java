package com.hkcmc.yeonjije_reservation.global.ratelimit;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.regex.Pattern;

// 회사 공인 IP 목록. 서버가 회사 밖에 있으면 사무실 전체가 IP 하나로 나가서, 이 IP들은 요청 한도를 크게 쓴다
// "203.0.113.10" 같은 IP 하나 또는 "198.51.100.0/24" 같은 범위(CIDR). IPv4·IPv6
// 값이 틀리면 서버가 시작하지 않는다 (조용히 무시하면 회사 전체가 낮은 한도에 걸린다)
public final class CompanyIpRanges {

    private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

    private static final String RATE_LIMIT_SETTING =
            "회사 IP 목록(app.rate-limit.company-ips, 환경 변수 운영 YJJ_RATE_LIMIT_COMPANY_IPS·개발 RATE_LIMIT_COMPANY_IPS)";

    private final List<Range> ranges;

    private CompanyIpRanges(List<Range> ranges) {
        this.ranges = ranges;
    }

    // 빈 값은 건너뛴다 (환경 변수가 비어 있으면 회사 IP 없음)
    public static CompanyIpRanges parse(List<String> entries) {
        return parse(entries, RATE_LIMIT_SETTING);
    }

    // setting: 값이 틀렸을 때 오류 문구에 넣을 설정 이름 (같은 형식을 관리자 허용 IP에도 써서, 어느 값을 고칠지 보이게)
    public static CompanyIpRanges parse(List<String> entries, String setting) {
        try {
            return new CompanyIpRanges(entries.stream()
                    .map(String::strip)
                    .filter(entry -> !entry.isEmpty())
                    .map(CompanyIpRanges::toRange)
                    .toList());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(setting + "에 " + e.getMessage(), e);
        }
    }

    public boolean contains(String ip) {
        if (ranges.isEmpty() || ip == null || !isIpLiteral(ip)) {
            return false;
        }
        byte[] address = toBytes(ip);
        return ranges.stream().anyMatch(range -> range.contains(address));
    }

    private static Range toRange(String entry) {
        String[] parts = entry.split("/", -1);
        if (parts.length > 2 || !isIpLiteral(parts[0])) {
            throw invalid(entry);
        }
        byte[] network = toBytes(parts[0]);
        int prefix = network.length * 8;
        if (parts.length == 2) {
            try {
                prefix = Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                throw invalid(entry);
            }
            if (prefix < 0 || prefix > network.length * 8) {
                throw invalid(entry);
            }
        }
        return new Range(network, prefix);
    }

    // IP 글자만 받는다. 호스트 이름을 넣으면 InetAddress가 DNS를 조회하므로 미리 막는다
    private static boolean isIpLiteral(String value) {
        return IPV4.matcher(value).matches() || value.contains(":");
    }

    private static byte[] toBytes(String ip) {
        try {
            return InetAddress.getByName(ip).getAddress();
        } catch (UnknownHostException e) {
            throw invalid(ip);
        }
    }

    private static IllegalArgumentException invalid(String entry) {
        return new IllegalArgumentException("IP 또는 범위(CIDR)가 아닌 값이 있습니다: " + entry);
    }

    private record Range(byte[] network, int prefix) {

        // 앞에서부터 prefix 비트가 같으면 범위 안. IPv4와 IPv6는 서로 맞지 않는다
        boolean contains(byte[] address) {
            if (address.length != network.length) {
                return false;
            }
            int fullBytes = prefix / 8;
            for (int i = 0; i < fullBytes; i++) {
                if (address[i] != network[i]) {
                    return false;
                }
            }
            int remainingBits = prefix % 8;
            if (remainingBits == 0) {
                return true;
            }
            int mask = 0xFF << (8 - remainingBits);
            return (address[fullBytes] & mask) == (network[fullBytes] & mask);
        }
    }
}
