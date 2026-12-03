package com.hkcmc.yeonjije_reservation.global.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

// 알림 발송용 비동기 스레드. 요청 처리 스레드는 메일 서버를 기다리지 않는다 비동기 스레드는 코딩하는게 아니다 진짜 개어렵다(Web-Flux 안쓰는 이유 깨달음 걍 곱게 가상스레드 ㄱ)
@Configuration
@EnableAsync
public class AsyncConfig {

    public static final String NOTIFICATION_EXECUTOR = "notificationExecutor";

    // 알림은 드물게 나가므로 작게 둔다. 큐가 차면 호출한 스레드가 직접 보낸다 (버리지 않게)
    @Bean(NOTIFICATION_EXECUTOR)
    Executor notificationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("notification-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }
}
