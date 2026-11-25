package com.knuawsteam2.backend.alert;

import java.time.Instant;
import org.springframework.scheduling.TaskScheduler;

/** 서버 메모리에서 시각을 맞추는 타이머. 서버가 재시작되면 일정이 사라진다. 로컬과 테스트용. */
public class LocalReminderTimer implements ReminderTimer {

    private final TaskScheduler scheduler;
    private final AlertReminderService service;

    public LocalReminderTimer(TaskScheduler scheduler, AlertReminderService service) {
        this.scheduler = scheduler;
        this.service = service;
    }

    @Override
    public void schedule(Long alertId, int round, Instant fireAt) {
        scheduler.schedule(() -> service.fire(alertId, round, Instant.now()), fireAt);
    }
}
