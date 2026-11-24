package com.knuawsteam2.backend.alert;

import java.time.Instant;

/** 회차별 재알림 처리 시각을 맞추는 곳. 구현은 메모리 타이머 또는 EventBridge Scheduler. */
public interface ReminderTimer {

    /** alertId 알림의 round 회차 재알림을 fireAt 에 처리하도록 일정을 만든다. */
    void schedule(Long alertId, int round, Instant fireAt);
}
