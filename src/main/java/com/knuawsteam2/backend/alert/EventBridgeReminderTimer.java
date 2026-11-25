package com.knuawsteam2.backend.alert;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.scheduler.model.ActionAfterCompletion;
import software.amazon.awssdk.services.scheduler.model.ConflictException;
import software.amazon.awssdk.services.scheduler.model.CreateScheduleRequest;
import software.amazon.awssdk.services.scheduler.model.FlexibleTimeWindow;
import software.amazon.awssdk.services.scheduler.model.FlexibleTimeWindowMode;
import software.amazon.awssdk.services.scheduler.model.Target;
import tools.jackson.databind.json.JsonMapper;

/**
 * 회차마다 EventBridge Scheduler 일정을 하나 만든다. 정해진 시각에 한 번 타이머 큐로 메시지를 보내고 일정은 스스로 지워진다.
 * 같은 이름의 일정이 이미 있으면 만든 것으로 본다. 그 밖의 오류는 던지고, 호출한 쪽({@link ReminderScheduleListener})이 로그를 남긴다.
 */
@Slf4j
@RequiredArgsConstructor
public class EventBridgeReminderTimer implements ReminderTimer {

    private static final DateTimeFormatter AT_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss").withZone(ZoneOffset.UTC);

    private final SchedulerClient schedulerClient;
    private final JsonMapper jsonMapper;
    private final String queueArn;
    private final String schedulerRoleArn;

    @Override
    public void schedule(Long alertId, int round, Instant fireAt) {
        String name = "dodam-reminder-" + alertId + "-" + round;
        CreateScheduleRequest request = CreateScheduleRequest.builder()
                .name(name)
                .groupName("default")
                .scheduleExpression("at(" + AT_FORMAT.format(fireAt) + ")")
                .scheduleExpressionTimezone("UTC")
                .flexibleTimeWindow(FlexibleTimeWindow.builder().mode(FlexibleTimeWindowMode.OFF).build())
                .actionAfterCompletion(ActionAfterCompletion.DELETE)
                .target(Target.builder()
                        .arn(queueArn)
                        .roleArn(schedulerRoleArn)
                        .input(jsonMapper.writeValueAsString(new ReminderTimerMessage(alertId, round)))
                        .build())
                .build();
        try {
            schedulerClient.createSchedule(request);
        } catch (ConflictException e) {
            log.info("이미 만든 재알림 일정이다 name={}", name);
        }
    }
}
