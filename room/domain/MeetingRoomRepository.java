package com.hkcmc.yeonjije_reservation.room.domain;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface MeetingRoomRepository extends JpaRepository<MeetingRoom, Long> {

    // 회의실은 "연지재" 1개뿐이다 (초기 데이터 Flyway V2)
    Optional<MeetingRoom> findFirstByOrderByIdAsc();

    // 회의실 행을 잠그고 읽는다 (SELECT ... FOR UPDATE). 승인(A6)은 이 잠금으로 한 줄로 서서
    // 서로 겹치는 두 예약이 동시에 승인되지 않는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT
                m
            FROM
                MeetingRoom m
            WHERE
                m.id = :id
            """)
    Optional<MeetingRoom> findByIdForUpdate(@Param("id") Long id);
}
