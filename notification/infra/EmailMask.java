package com.hkcmc.yeonjije_reservation.notification.infra;

// 로그에 남길 이메일 가리기: 앞 2글자 + *** + @도메인 (chulsoo@example.com → ch***@example.com)
// 이메일은 개인정보라 로그에 그대로 남기지 않는다 (명세 부록 "이름·연락처·이메일은 로그에 남기지 않는다")
// 도메인은 남긴다: 사내(hkcmc.co.kr)·외부 메일 중 어디서 문제가 났는지 볼 수 있게
final class EmailMask {

    private static final String HIDDEN = "***";
    private static final int VISIBLE_LENGTH = 2;

    private EmailMask() {
    }

    static String mask(String email) {
        String masked = HIDDEN;
        int at = (email == null) ? -1 : email.lastIndexOf('@');
        if (at > 0) {
            String local = email.substring(0, at);
            int visible = Math.min(VISIBLE_LENGTH, local.length() - 1); // 1글자 아이디는 다 가린다
            masked = local.substring(0, Math.max(visible, 0)) + HIDDEN + email.substring(at);
        }
        return masked;
    }
}
