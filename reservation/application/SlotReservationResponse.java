package com.hkcmc.yeonjije_reservation.reservation.application;

import java.time.LocalDate;
import java.util.List;

import com.hkcmc.yeonjije_reservation.reservation.application.ReservationAppliedResponse.ApplicantSummary;
import com.hkcmc.yeonjije_reservation.reservation.domain.Applicant;
import com.hkcmc.yeonjije_reservation.reservation.domain.Reservation;
import com.hkcmc.yeonjije_reservation.reservation.domain.ReservationStatus;

// U7 응답 (예약된 시간 상세 팝업). 로그인 없이 다른 이용자에게 보이는 응답이라 필드를 여기 적은 것만 둔다
// id·예약번호·연락처·이메일은 넣지 않는다 (예약번호·성함·연락처는 U5·U6 본인 확인 값)
// 비공개면 서버에서 title·applicant를 null로 만든다 (값을 내려보내고 화면에서 가리면 개발자 도구로 보인다)
// 개인정보를 파기한 지난 예약도 비공개로 준다 (이름·목적 자리에 "(파기됨)"이 보이지 않게)
public record SlotReservationResponse(
        ReservationStatus status,
        LocalDate date,
        List<String> timeRanges,
        boolean infoPublic,
        String title,
        ApplicantSummary applicant) {

    public static SlotReservationResponse from(Reservation reservation) {
        boolean infoPublic = reservation.isInfoPublic() && reservation.getPersonalInfoDestroyedAt() == null;
        String title = null;
        ApplicantSummary applicant = null;
        if (infoPublic) {
            Applicant info = reservation.getApplicant();
            title = reservation.getPurpose();
            applicant = new ApplicantSummary(info.getName(), info.getOrganization(), info.getPosition());
        }
        return new SlotReservationResponse(
                reservation.getStatus(),
                reservation.getReservationDate(),
                reservation.getTime().slots().toRanges(),
                infoPublic,
                title,
                applicant);
    }
}
