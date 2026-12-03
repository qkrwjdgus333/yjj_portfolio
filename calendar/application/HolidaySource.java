package com.hkcmc.yeonjije_reservation.calendar.application;

import java.time.YearMonth;
import java.util.List;

// 한 달치 공휴일을 가져온다. 구현은 calendar.infra (공공데이터포털)
// 실패하면 HolidayFetchException: 동기화는 그 달을 건드리지 않는다 (응답이 이상할 때 공휴일을 지워 버리지 않게)
public interface HolidaySource {

    // 키 등 설정이 있어 조회할 수 있는지. false면 동기화가 조회를 건너뛴다
    boolean isConfigured();

    List<Holiday> fetchMonth(YearMonth month);
}
