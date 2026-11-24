package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.scheduler.model.ActionAfterCompletion;
import software.amazon.awssdk.services.scheduler.model.ConflictException;
import software.amazon.awssdk.services.scheduler.model.CreateScheduleRequest;
import software.amazon.awssdk.services.scheduler.model.FlexibleTimeWindowMode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class EventBridgeReminderTimerTest {

    private static final String QUEUE_ARN = "arn:aws:sqs:ap-northeast-2:000000000000:reminder";
    private static final String ROLE_ARN = "arn:aws:iam::000000000000:role/scheduler";

    @Mock
    SchedulerClient schedulerClient;

    JsonMapper jsonMapper = JsonMapper.builder().build();
    EventBridgeReminderTimer timer;

    @BeforeEach
    void setUp() {
        timer = new EventBridgeReminderTimer(schedulerClient, jsonMapper, QUEUE_ARN, ROLE_ARN);
    }

    @Test
    void 회차별_일정을_UTC_한_번_실행으로_만든다() {
        timer.schedule(42L, 2, Instant.parse("2026-11-25T03:20:05.987Z"));

        ArgumentCaptor<CreateScheduleRequest> captor = ArgumentCaptor.forClass(CreateScheduleRequest.class);
        verify(schedulerClient).createSchedule(captor.capture());
        CreateScheduleRequest request = captor.getValue();
        assertThat(request.name()).isEqualTo("dodam-reminder-42-2");
        assertThat(request.groupName()).isEqualTo("default");
        assertThat(request.scheduleExpression()).isEqualTo("at(2026-11-25T03:20:05)");
        assertThat(request.scheduleExpressionTimezone()).isEqualTo("UTC");
        assertThat(request.flexibleTimeWindow().mode()).isEqualTo(FlexibleTimeWindowMode.OFF);
        assertThat(request.actionAfterCompletion()).isEqualTo(ActionAfterCompletion.DELETE);
        assertThat(request.target().arn()).isEqualTo(QUEUE_ARN);
        assertThat(request.target().roleArn()).isEqualTo(ROLE_ARN);
        assertThat(jsonMapper.readTree(request.target().input()))
                .isEqualTo(jsonMapper.readTree("{\"alertId\":42,\"round\":2}"));
    }

    @Test
    void 같은_이름의_일정이_이미_있으면_넘어간다() {
        given(schedulerClient.createSchedule(any(CreateScheduleRequest.class)))
                .willThrow(ConflictException.builder().message("exists").build());

        assertThatCode(() -> timer.schedule(42L, 1, Instant.parse("2026-11-25T03:20:05Z")))
                .doesNotThrowAnyException();
    }

    @Test
    void 그_밖의_오류는_밖으로_던진다() {
        given(schedulerClient.createSchedule(any(CreateScheduleRequest.class)))
                .willThrow(new IllegalStateException("denied"));

        assertThatThrownBy(() -> timer.schedule(42L, 1, Instant.parse("2026-11-25T03:20:05Z")))
                .isInstanceOf(IllegalStateException.class);
    }
}
