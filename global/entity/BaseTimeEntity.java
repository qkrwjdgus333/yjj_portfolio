package com.hkcmc.yeonjije_reservation.global.entity;

import java.time.LocalDateTime;

import org.springframework.data.annotation.LastModifiedDate;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

@Getter
@MappedSuperclass
public abstract class BaseTimeEntity extends BaseCreatedTimeEntity{

    @LastModifiedDate //저장될 때와 수정 될 때마다 현재 시각으로 바꾸려고 했음
    @Column(nullable = false)
    private LocalDateTime updatedAt;
    
}
