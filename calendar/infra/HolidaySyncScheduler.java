package com.hkcmc.yeonjije_reservation.calendar.infra;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.hkcmc.yeonjije_reservation.calendar.application.HolidaySyncService;
import com.hkcmc.yeonjije_reservation.reservation.application.ReservationHolidayRejectService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 매일 04:00(KST)과 서버 시작 때 공휴일을 동기화하고, 이어서 휴일이 된 날의 예약을 자동 거절한다 (명세 1-13)
// 스케줄과 함께 꺼진다(app.scheduling.enabled=false, 테스트): 시작 때 동기화는 @Scheduled가 아니라 따로 막아야 테스트 컨텍스트가 뜰 때마다 실제 API를 부르지 않음!
// 동기화는 부가 기능이라 어떤 실패도 밖으로 내보내지 않는다. 특히 시작 리스너에서 예외가 나가면 Spring Boot가 서버를 종료
// 거의 그럴 일은 없겠지만 혹시라도 서버를 여러 대로 늘려서 동시에 동기화할 일이 생기면 ShedLock 적용해주세요 혹시라도.. (안 그러면 서버마다 같은 시각에 동기화가 돌아서 날짜 행을 동시에 만들다 중복 키가 날 수 있어요)
@Slf4j
@Component
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class HolidaySyncScheduler {

    public static final String CRON = "0 0 4 * * *";
    public static final String ZONE = "Asia/Seoul";

    private final HolidaySyncService syncService;
    private final ReservationHolidayRejectService holidayRejectService;
    private final TaskScheduler taskScheduler;
    private final Clock clock;

    @Scheduled(cron = CRON, zone = ZONE)
    public void syncDaily() {
        syncSafely("04:00");
    }

    // 시작 때 동기화는 스케줄 스레드에 맡기고 바로 돌아온다
    // main 스레드에서 돌리면 API가 응답하지 않을 때 그동안 서버 준비 완료(Readiness)가 늦어진다 계속 늦춰지면 비상임
    @EventListener(ApplicationReadyEvent.class)
    public void syncOnStartup() {
        taskScheduler.schedule(() -> syncSafely("서버 시작"), clock.instant());
    }

    // 동기화가 실패해도 자동 거절은 한다: 지난 실행까지 들어온 휴일의 예약이 남아 있을 수 있다
    private void syncSafely(String when) {
        try {
            syncService.sync();
        } catch (RuntimeException e) {
            // DB 오류 문구에는 SQL이 섞일 수 있어 예외 종류만 남긴다. 키는 DB 쪽 예외에 들어가지 않는다
            log.error("공휴일 동기화 실패({}) - 서버는 계속 동작하고 다음 04:00에 다시 시도: error={}", when,
                    e.getClass().getName());
        }
        try {
            holidayRejectService.rejectOnHolidays();
        } catch (RuntimeException e) {
            // 건별 실패는 ReservationHolidayRejectService가 처리한다. 여기서는 조회 자체가 실패한 경우(DB 끊김 등)만 잡는다
            log.error("휴일 자동 거절 실패({}) - 다음 04:00에 다시 시도: error={}", when, e.getClass().getName());
        }
    }
}
