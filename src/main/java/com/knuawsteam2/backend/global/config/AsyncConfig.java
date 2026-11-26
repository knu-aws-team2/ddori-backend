package com.knuawsteam2.backend.global.config;

import java.util.concurrent.RejectedExecutionHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig {

    /** 쉬운 말 변환 전용 실행기. 외부 호출이 느려져도 요청 스레드와 다른 작업에 영향이 없게 따로 둔다. */
    @Bean(name = "easyMessageExecutor")
    public ThreadPoolTaskExecutor easyMessageExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("easy-msg-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        // 종료 때 실제로 기다리게 하는 값. 재시도를 포함한 변환 한 건이 최대 27초쯤 걸린다.
        executor.setAwaitTerminationSeconds(30);
        executor.setRejectedExecutionHandler(logAndDiscard("easyMessageExecutor"));
        return executor;
    }

    /** 보호자 스트림 전달 전용 실행기. 보내기가 느려져도 아이의 응답 요청에 영향이 없게 따로 둔다. */
    @Bean(name = "guardianEventExecutor")
    public ThreadPoolTaskExecutor guardianEventExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("guardian-event-");
        executor.setRejectedExecutionHandler(logAndDiscard("guardianEventExecutor"));
        return executor;
    }

    /** 재알림 일정 만들기 전용 실행기. 일정 서비스 호출이 느려져도 알림 저장과 다른 작업에 영향이 없게 따로 둔다. */
    @Bean(name = "reminderExecutor")
    public ThreadPoolTaskExecutor reminderExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("reminder-");
        executor.setRejectedExecutionHandler(logAndDiscard("reminderExecutor"));
        return executor;
    }

    /** Web Push 발송 전용 실행기. 푸시 서버가 느려도 SSE와 요청 처리에 영향이 없게 따로 둔다. */
    @Bean(name = "pushExecutor")
    public ThreadPoolTaskExecutor pushExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        // 재알림은 응답 없는 아이마다 작업이 하나씩 한꺼번에 들어온다. 놓치면 안 되는 알림이라 대기열을 넉넉히 둔다.
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("push-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.setRejectedExecutionHandler(logAndDiscard("pushExecutor"));
        return executor;
    }

    /** 대기열이 가득 차면 예외를 던지지 않고 버린다. 저장은 이미 끝났으니 변환은 PENDING 으로, 스트림 전달은 건너뛴 채 남는다. */
    static RejectedExecutionHandler logAndDiscard(String executorName) {
        return (task, executor) -> log.warn("비동기 작업 대기열이 가득 차 작업을 버렸습니다. executor={}", executorName);
    }
}
