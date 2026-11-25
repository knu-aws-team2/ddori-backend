package com.knuawsteam2.backend.alert;

import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

class LocalReminderTimerTest {

    ThreadPoolTaskScheduler scheduler;
    AlertReminderService service;
    LocalReminderTimer timer;

    @BeforeEach
    void setUp() {
        scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.initialize();
        service = mock(AlertReminderService.class);
        timer = new LocalReminderTimer(scheduler, service);
    }

    @AfterEach
    void tearDown() {
        scheduler.shutdown();
    }

    @Test
    void 발화_시각이_되면_해당_회차를_처리한다() {
        timer.schedule(7L, 1, Instant.now().plusMillis(200));

        await().atMost(Duration.ofSeconds(3)).untilAsserted(() ->
                verify(service).fire(eq(7L), eq(1), any(Instant.class)));
    }
}
