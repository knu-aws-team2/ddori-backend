package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.knuawsteam2.backend.global.aws.AwsConfig;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.support.DefaultLifecycleProcessor;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.sqs.SqsClient;

class ReminderSqsConfigTest {

    private static final String[] EVENTBRIDGE = {
        "guardian.reminder.timer=eventbridge",
        "guardian.reminder.queue-url=https://sqs.ap-northeast-2.amazonaws.com/000000000000/reminder",
        "guardian.reminder.queue-arn=arn:aws:sqs:ap-northeast-2:000000000000:reminder",
        "guardian.reminder.scheduler-role-arn=arn:aws:iam::000000000000:role/scheduler",
        "guardian.reminder.region=ap-northeast-2"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ReminderConfig.class, ReminderSqsConfig.class)
            .withBean(AlertReminderService.class, () -> mock(AlertReminderService.class));

    @Test
    void 기본값이면_EventBridge_빈이_없다() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(SchedulerClient.class);
            assertThat(context).doesNotHaveBean(SqsClient.class);
            assertThat(context).doesNotHaveBean(EventBridgeReminderTimer.class);
            assertThat(context).doesNotHaveBean(SqsReminderHandler.class);
            assertThat(context).doesNotHaveBean(SqsReminderPoller.class);
        });
    }

    @Test
    void 필수_값이_하나라도_비면_서버가_뜨지_않는다() {
        String[][] cases = {
            {"queue-url", "REMINDER_QUEUE_URL"},
            {"queue-arn", "REMINDER_QUEUE_ARN"},
            {"scheduler-role-arn", "REMINDER_SCHEDULER_ROLE_ARN"}
        };
        for (String[] c : cases) {
            String[] values = java.util.Arrays.stream(EVENTBRIDGE)
                    .filter(v -> !v.startsWith("guardian.reminder." + c[0] + "="))
                    .toArray(String[]::new);
            runner.withPropertyValues(values).run(context -> assertThat(context).hasFailed()
                    .getFailure().rootCause().hasMessageContaining(c[1]));
        }
    }

    @Test
    void 재난문자_SQS와_함께_켜도_SqsClient_주입이_모호하지_않다() {
        runner.withUserConfiguration(DisasterMessageSqsConfig.class)
                // 컨텍스트가 뜰 때 poller 스레드가 시작되지 않게 SmartLifecycle 자동 시작을 막는다. 실제 SQS 호출이 없다.
                .withBean("lifecycleProcessor", DefaultLifecycleProcessor.class, () -> new DefaultLifecycleProcessor() {
                    @Override
                    public void onRefresh() {}
                })
                .withBean(DisasterAlertService.class, () -> mock(DisasterAlertService.class))
                .withBean(Validator.class, () -> Validation.buildDefaultValidatorFactory().getValidator())
                .withPropertyValues(EVENTBRIDGE)
                .withPropertyValues(
                        "disaster-message.sqs.enabled=true",
                        "disaster-message.sqs.queue-url=https://sqs.ap-northeast-2.amazonaws.com/000000000000/disaster",
                        "disaster-message.sqs.region=ap-northeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(SqsReminderPoller.class);
                    assertThat(context).hasSingleBean(SqsDisasterMessagePoller.class);
                    assertThat(context).hasBean("reminderSqsClient").hasBean("disasterMessageSqsClient");
                    assertThat(context.getBeansOfType(SqsClient.class)).hasSize(2);
                    assertThat(context.getBean(SqsReminderPoller.class).isRunning()).isFalse();
                });
    }

    @Test
    void 개별_리전이_비어_있으면_공통_aws_region을_쓴다() {
        String[] withoutRegion = java.util.Arrays.stream(EVENTBRIDGE)
                .filter(v -> !v.startsWith("guardian.reminder.region="))
                .toArray(String[]::new);
        runner.withUserConfiguration(AwsConfig.class)
                .withBean("lifecycleProcessor", DefaultLifecycleProcessor.class, () -> new DefaultLifecycleProcessor() {
                    @Override
                    public void onRefresh() {}
                })
                .withPropertyValues(withoutRegion)
                .withPropertyValues("aws.region=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    SchedulerClient schedulerClient = context.getBean("reminderSchedulerClient", SchedulerClient.class);
                    SqsClient sqsClient = context.getBean("reminderSqsClient", SqsClient.class);
                    assertThat(schedulerClient.serviceClientConfiguration().region()).isEqualTo(Region.AP_SOUTHEAST_2);
                    assertThat(sqsClient.serviceClientConfiguration().region()).isEqualTo(Region.AP_SOUTHEAST_2);
                    assertThat(context.getBean(SqsReminderPoller.class).isRunning()).isFalse();
                });
    }
}
