package com.hkcmc.yeonjije_reservation.admin.application;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hkcmc.yeonjije_reservation.admin.domain.Admin;
import com.hkcmc.yeonjije_reservation.admin.domain.AdminRepository;
import com.hkcmc.yeonjije_reservation.global.error.BusinessException;
import com.hkcmc.yeonjije_reservation.global.error.ErrorCode;
import com.hkcmc.yeonjije_reservation.global.error.TooManyRequestsException;

@Service
public class AdminLoginService {

    // BCrypt는 72바이트까지만 비교한다 (넘으면 예외). 그보다 긴 비밀번호는 비교 없이 실패로 본다
    // 관리자 비밀번호 해시를 만드는 도구(PasswordHashTool)도 이 길이를 넘는 비밀번호는 받지 않는다
    public static final int MAX_PASSWORD_BYTES = 72;

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter loginAttemptLimiter;
    // 없는 아이디도 해시 비교를 한 번 해서, 응답 시간으로 아이디가 있는지 알 수 없게 한다
    private final String dummyHash;

    public AdminLoginService(AdminRepository adminRepository, PasswordEncoder passwordEncoder,
            LoginAttemptLimiter loginAttemptLimiter) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    // A1. 검사 순서: 잠금(429 LOGIN_LOCKED) → 아이디·비밀번호(401 LOGIN_FAILED, 무엇이 틀렸는지 구분하지 않음)
    // DB 비교(utf8mb4_unicode_ci)는 악센트도 무시해서 "ádmin"으로도 admin 행이 나온다. 잠금은 다른 아이디로 세므로
    // 그대로 두면 변형마다 5번씩 대입할 수 있다 → 잠금과 같은 기준(대소문자만 무시)으로 맞을 때만 그 관리자로 본다
    @Transactional(readOnly = true)
    public LoginAdmin login(String loginId, String password) {
        long lockedSeconds = loginAttemptLimiter.lockedSeconds(loginId);
        if (lockedSeconds > 0) {
            throw new TooManyRequestsException(ErrorCode.LOGIN_LOCKED, lockedSeconds);
        }

        Optional<Admin> admin = adminRepository.findByLoginIdAndDeletedAtIsNull(loginId.trim())
                .filter(found -> LoginAttemptLimiter.sameLoginId(found.getLoginId(), loginId));
        boolean matches = passwordMatches(password, admin.map(Admin::getPasswordHash).orElse(dummyHash))
                && admin.isPresent();
        if (!matches) {
            loginAttemptLimiter.recordFailure(loginId);
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }

        loginAttemptLimiter.reset(loginId);
        return LoginAdmin.from(admin.get());
    }

    private boolean passwordMatches(String password, String hash) {
        boolean tooLong = password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
        return !tooLong && passwordEncoder.matches(password, hash);
    }
}
