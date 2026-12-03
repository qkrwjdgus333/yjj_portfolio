package com.hkcmc.yeonjije_reservation.global.error;

import java.util.regex.Pattern;

// 요청에서 온 글자(주소, 헤더, 예외 메시지)를 로그에 쓰기 전에 정리한다
// 줄바꿈(%0d%0a, 유니코드 줄바꿈 U+0085·U+2028·U+2029 등)이 그대로 들어가면 로그에 가짜 줄을 끼워 넣을 수 있어서, 제어 문자는 _로 바꾸고 길이를 자른다
public final class LogText {

    static final int MAX_LENGTH = 200;
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}\\u0085\\u2028\\u2029]");

    private LogText() {
    }

    public static String clean(String text) {
        if (text == null) {
            return null;
        }
        String cleaned = CONTROL.matcher(text).replaceAll("_");
        return (cleaned.length() > MAX_LENGTH) ? cleaned.substring(0, MAX_LENGTH) + "…" : cleaned;
    }
}
