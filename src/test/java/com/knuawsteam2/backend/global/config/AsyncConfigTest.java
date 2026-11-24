package com.knuawsteam2.backend.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

class AsyncConfigTest {

    @Test
    void 대기열이_가득_차_거절된_작업은_예외_없이_버린다() {
        ThreadPoolTaskExecutor executor = new AsyncConfig().easyMessageExecutor();
        executor.initialize();
        try {
            assertThatCode(() -> AsyncConfig.logAndDiscard("easyMessageExecutor")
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

    @Test
    void 버린_작업의_경고_로그에_실행기_이름이_들어간다() {
        Logger logger = (Logger) LoggerFactory.getLogger(AsyncConfig.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        ThreadPoolTaskExecutor executor = new AsyncConfig().guardianEventExecutor();
        executor.initialize();
        try {
            AsyncConfig.logAndDiscard("guardianEventExecutor")
                    .rejectedExecution(() -> { }, executor.getThreadPoolExecutor());

            assertThat(appender.list).anyMatch(e -> e.getFormattedMessage().contains("guardianEventExecutor"));
        } finally {
            logger.detachAppender(appender);
            executor.shutdown();
        }
    }
}
