package com.hkcmc.yeonjije_reservation.admin.presentation;

import jakarta.validation.constraints.NotBlank;

// 요청 Body. 화면 문구: "아이디를 입력해 주세요" / "비밀번호를 입력해 주세요"
public record AdminLoginRequest(
        @NotBlank(message = "아이디를 입력해 주세요.")
        String loginId,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        String password) {

    // 아이디만 앞뒤 공백을 지운다. 비밀번호는 입력 그대로 비교한다
    public AdminLoginRequest {
        loginId = (loginId == null) ? null : loginId.trim();
    }
}
