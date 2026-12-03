package com.hkcmc.yeonjije_reservation.reservation.domain;

// 승인 대기 예약의 겹침 상태 (저장하지 않고 조회할 때 계산)
public enum ConflictType {
    NONE,     // 겹치는 예약 없음
    PENDING,  // 다른 승인 대기와 겹침 → 화면 "시간 겹침"
    APPROVED  // 승인 완료와 겹침 → 화면 "승인 불가" (PENDING보다 우선)
}
