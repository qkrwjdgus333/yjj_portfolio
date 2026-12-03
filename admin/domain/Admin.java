package com.hkcmc.yeonjije_reservation.admin.domain;

import java.time.LocalDateTime;
import java.util.Objects;

import com.hkcmc.yeonjije_reservation.global.entity.BaseCreatedTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "admin",
        uniqueConstraints = @UniqueConstraint(name = "UK_ADMIN_LOGIN_ID", columnNames = "login_id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Admin extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 삭제된 관리자의 아이디도 다시 쓰지 않는다 (UK 유지)
    @Column(nullable = false, length = 50)
    private String loginId;

    @Column(nullable = false, length = 60) // BCrypt 해시 길이
    private String passwordHash;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 100) // 신청 즉시 승인 요청 메일을 받는 주소
    private String email;

    private LocalDateTime deletedAt;

    // 관리자 계정은 회원가입 없이 초기 데이터로 만든다. 테스트, 초기 데이터 코드에서 쓰는 생성 메서드
    public static Admin create(String loginId, String passwordHash, String name, String email) {
        Admin admin = new Admin();
        admin.loginId = Objects.requireNonNull(loginId);
        admin.passwordHash = Objects.requireNonNull(passwordHash);
        admin.name = Objects.requireNonNull(name);
        admin.email = Objects.requireNonNull(email);
        return admin;
    }
}
