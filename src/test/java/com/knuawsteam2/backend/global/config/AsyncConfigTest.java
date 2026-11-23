package com.knuawsteam2.backend.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

class AsyncConfigTest {

    @Test
    void 대기열이_가득_차_거절된_작업은_예외_없이_버린다() {
        ThreadPoolTaskExecutor executor = new AsyncConfig().easyMessageExecutor();
        executor.initialize();
        try {
            assertThatCode(() -> AsyncConfig.logAndDiscard()
                    .rejectedExecution(() -> { }, executor.getThreadPoolExecutor()))
                    .doesNotThrowAnyException();
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void 실행기_설정은_스레드_2개와_접두사를_쓴다() {
        ThreadPoolTaskExecutor executor = new AsyncConfig().easyMessageExecutor();

        assertThat(executor.getCorePoolSize()).isEqualTo(2);
        assertThat(executor.getMaxPoolSize()).isEqualTo(2);
        assertThat(executor.getThreadNamePrefix()).isEqualTo("easy-msg-");
    }

    @Test
    void 종료할_때_진행_중인_작업을_30초까지_기다린다() {
        ThreadPoolTaskExecutor executor = new AsyncConfig().easyMessageExecutor();

        assertThat(ReflectionTestUtils.getField(executor, "waitForTasksToCompleteOnShutdown")).isEqualTo(true);
        assertThat(ReflectionTestUtils.getField(executor, "awaitTerminationMillis")).isEqualTo(30_000L);
    }
}
