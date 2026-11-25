package com.knuawsteam2.backend.alert;

/** EventBridge Scheduler 가 타이머 큐에 넣는 메시지 본문. {@code {"alertId":42,"round":2}} */
public record ReminderTimerMessage(Long alertId, int round) {
}
