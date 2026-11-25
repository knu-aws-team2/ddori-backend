package com.knuawsteam2.backend.alert;

import java.time.Duration;
import java.time.Instant;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 무응답 재알림 설정.
 *
 * @param timer           재알림 시각을 맞추는 방식. local(메모리) 또는 eventbridge.
 * @param firstDelay      알림을 받은 뒤 첫 재알림까지 걸리는 시간.
 * @param interval        재알림 사이 간격.
 * @param maxCount        재알림 최대 횟수.
 * @param queueUrl        eventbridge 일 때 타이머가 보내는 SQS 큐 URL.
 * @param queueArn        같은 큐의 ARN. Scheduler 대상.
 * @param schedulerRoleArn Scheduler 가 큐에 보낼 때 맡는 역할 ARN.
 * @param region          AWS 리전. 비우면 SDK 기본 방식으로 찾는다.
 * @param waitTime        큐 롱 폴링 대기 시간.
 * @param maxMessages     한 번에 받을 메시지 수.
 */
@ConfigurationProperties("guardian.reminder")
public record ReminderProperties(
        String timer,
        Duration firstDelay,
        Duration interval,
        Integer maxCount,
        String queueUrl,
        String queueArn,
        String schedulerRoleArn,
        String region,
        Duration waitTime,
        Integer maxMessages) {

    public ReminderProperties {
        if (timer == null || timer.isBlank()) {
            timer = "local";
        }
        if (!timer.equalsIgnoreCase("local") && !timer.equalsIgnoreCase("eventbridge")) {
            throw new IllegalArgumentException(
                    "REMINDER_TIMER는 local 또는 eventbridge여야 한다. 받은 값: " + timer);
        }
        if (firstDelay == null) {
            firstDelay = Duration.ofMinutes(10);
        }
        if (interval == null) {
            interval = Duration.ofMinutes(10);
        }
        if (maxCount == null) {
            maxCount = 2;
        }
        if (waitTime == null) {
            waitTime = Duration.ofSeconds(20);
        }
        if (maxMessages == null) {
            maxMessages = 10;
        }
        if (maxCount < 1) {
            throw new IllegalArgumentException("guardian.reminder.max-count는 1 이상이어야 한다.");
        }
        if (maxMessages < 1 || maxMessages > 10) {
            throw new IllegalArgumentException("guardian.reminder.max-messages는 1~10이어야 한다.");
        }
        if (firstDelay.isZero() || firstDelay.isNegative()) {
            throw new IllegalArgumentException("guardian.reminder.first-delay는 0보다 커야 한다.");
        }
        if (interval.isZero() || interval.isNegative()) {
            throw new IllegalArgumentException("guardian.reminder.interval은 0보다 커야 한다.");
        }
    }

    /** round 회차 재알림을 처리할 시각. 첫 회차는 base + firstDelay, 그 뒤로 interval 씩 늦다. */
    public Instant fireAt(Instant base, int round) {
        return base.plus(firstDelay).plus(interval.multipliedBy(round - 1L));
    }
}
