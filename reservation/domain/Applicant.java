package com.hkcmc.yeonjije_reservation.reservation.domain;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 신청자 정보 (RESERVATION 테이블의 applicant_* 컬럼). 회원가입이 없어 예약마다 따로 저장한다
@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Applicant {

    public static final int MAX_NAME_LENGTH = 50;
    public static final int MAX_ORGANIZATION_LENGTH = 100;
    public static final int MAX_POSITION_LENGTH = 50;
    public static final int MAX_EMAIL_LENGTH = 100;
    // 개인정보를 파기한 칸에 넣는 문구. 칸이 NOT NULL이라 비우지 않고 이 문구를 넣는다 (관리자 화면에 그대로 보인다)
    public static final String DESTROYED = "(파기됨)";

    @Column(name = "applicant_name", nullable = false, length = MAX_NAME_LENGTH)
    private String name;

    @Column(name = "applicant_org", nullable = false, length = MAX_ORGANIZATION_LENGTH)
    private String organization;

    @Column(name = "applicant_position", nullable = false, length = MAX_POSITION_LENGTH)
    private String position;

    @Column(name = "applicant_phone", nullable = false, length = 11) // 숫자만
    private String phone;

    @Column(name = "applicant_email", nullable = false, length = MAX_EMAIL_LENGTH)
    private String email;

    // 앞뒤 공백을 지워서 저장한다 (길이·형식은 요청 검증에서 이미 확인)
    public static Applicant of(String name, String organization, String position, PhoneNumber phone, String email) {
        Applicant applicant = new Applicant();
        applicant.name = Objects.requireNonNull(name).trim();
        applicant.organization = Objects.requireNonNull(organization).trim();
        applicant.position = Objects.requireNonNull(position).trim();
        applicant.phone = Objects.requireNonNull(phone).value();
        applicant.email = Objects.requireNonNull(email).trim();
        return applicant;
    }

    // 개인정보를 파기한 신청자. 연락처·이메일은 빈 값이라 본인 확인(U4~U6)에 다시 걸리지 않고 메일도 갈 곳이 없다
    static Applicant destroyed() {
        Applicant applicant = new Applicant();
        applicant.name = DESTROYED;
        applicant.organization = DESTROYED;
        applicant.position = DESTROYED;
        applicant.phone = "";
        applicant.email = "";
        return applicant;
    }

    // 본인 확인: 성함 + 연락처가 모두 같아야 한다
    public boolean matches(String name, PhoneNumber phone) {
        return name != null && phone != null
                && this.name.equals(name.trim())
                && this.phone.equals(phone.value());
    }
}
