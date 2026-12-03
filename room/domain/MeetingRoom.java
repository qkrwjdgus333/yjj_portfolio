package com.hkcmc.yeonjije_reservation.room.domain;

import java.util.Objects;

import com.hkcmc.yeonjije_reservation.global.entity.BaseCreatedTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingRoom extends BaseCreatedTimeEntity{


    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    // 운영 데이터는 초기 SQL로 넣는다. 테스트, 초기 데이터 코드에서 쓰는 생성 메서드
    public static MeetingRoom create(String name) {
        MeetingRoom room = new MeetingRoom();
        room.name = Objects.requireNonNull(name).trim();
        return room;
    }
}
