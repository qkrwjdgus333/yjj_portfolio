package com.hkcmc.yeonjije_reservation.notification.domain;

// 알림 4종 (화면 N 프레임)
public enum NotificationType {
    ADMIN_REQUEST, // 신청 즉시 → 관리자 전원: 승인 요청
    RECEIVED,      // 신청 즉시 → 신청자: 접수 확인 (승인 대기)
    APPROVED,      // 승인 시 → 신청자: 예약 확정
    REJECTED       // 거절 시 → 신청자: 거절 안내 (사유)
}
