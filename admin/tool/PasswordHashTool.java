package com.hkcmc.yeonjije_reservation.admin.tool;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.hkcmc.yeonjije_reservation.admin.application.AdminLoginService;

// 관리자 비밀번호의 BCrypt 해시를 만든다 (관리자 계정은 SQL로 넣는다. README "관리자 계정 추가·삭제")
// 실행: backend에서 ./gradlew -q hashPassword → 비밀번호를 입력하면 해시 한 줄을 출력한다
// 비밀번호는 명령어 뒤에 붙이지 않고 실행 뒤 입력받는다 (터미널 기록·프로세스 목록에 남지 않게)
// 서버(Spring)는 띄우지 않는다. 로그인과 같은 BCryptPasswordEncoder라 만든 해시로 바로 로그인된다
public final class PasswordHashTool {

    static final int MIN_PASSWORD_LENGTH = 8;

    private PasswordHashTool() {
    }

    public static void main(String[] args) throws IOException {
        String password = readPassword();
        try {
            System.out.println(hash(password));
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    // 길이가 맞으면 BCrypt 해시($2a$10$로 시작하는 60자)를 돌려준다
    static String hash(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("비밀번호를 입력해 주세요.");
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("비밀번호는 " + MIN_PASSWORD_LENGTH + "자 이상이어야 합니다.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > AdminLoginService.MAX_PASSWORD_BYTES) {
            // BCrypt는 72바이트까지만 비교해서, 더 긴 비밀번호는 로그인이 항상 실패한다 (AdminLoginService)
            throw new IllegalArgumentException("비밀번호가 너무 깁니다. 72바이트(영문 72자, 한글 24자) 이하로 입력해 주세요.");
        }
        if (password.indexOf('�') >= 0) {
            // 입력을 UTF-8로 읽는데 PowerShell·cmd는 한글을 CP949로 보내서 깨진 문자(�)가 된다
            // 그대로 해시를 만들면 원래 비밀번호로는 로그인이 안 된다 (점검 6 L1)
            throw new IllegalArgumentException("비밀번호에 깨진 문자가 있습니다. Git Bash에서 실행하거나 영문·숫자·기호로 입력해 주세요.");
        }
        return new BCryptPasswordEncoder().encode(password);
    }

    // 터미널이면 입력이 화면에 보이지 않게 받는다. Gradle로 실행하면 터미널이 없어 한 줄로 받는다(입력이 화면에 보임)
    private static String readPassword() throws IOException {
        Console console = System.console();
        if (console != null) {
            char[] typed = console.readPassword("비밀번호: ");
            return typed == null ? null : new String(typed);
        }
        PrintStream prompt = System.err; // 안내는 stderr로: stdout에는 해시만 나가게
        prompt.print("비밀번호(입력이 화면에 보입니다): ");
        prompt.flush();
        return new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)).readLine();
    }
}
