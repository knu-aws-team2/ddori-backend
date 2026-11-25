package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.aws.AwsProperties;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.scheduler.SchedulerClientBuilder;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code guardian.reminder.timer=eventbridge}일 때만 EventBridge Scheduler 타이머와 타이머 큐 수신을 켠다.
 * 기본(local)은 AWS 없이 돈다. 자격 증명은 AWS SDK 기본 방식으로 찾는다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "guardian.reminder", name = "timer", havingValue = "eventbridge")
public class ReminderSqsConfig {

    @Bean
    SchedulerClient reminderSchedulerClient(
            ReminderProperties properties, ObjectProvider<AwsProperties> awsPropertiesProvider) {
        requireSettings(properties);
        SchedulerClientBuilder builder = SchedulerClient.builder();
        resolveRegion(properties.region(), awsPropertiesProvider).ifPresent(builder::region);
        return builder.build();
    }

    @Bean
    SqsClient reminderSqsClient(
            ReminderProperties properties, ObjectProvider<AwsProperties> awsPropertiesProvider) {
        requireSettings(properties);
        SqsClientBuilder builder = SqsClient.builder();
        resolveRegion(properties.region(), awsPropertiesProvider).ifPresent(builder::region);
        return builder.build();
    }

    @Bean
    EventBridgeReminderTimer eventBridgeReminderTimer(
            @Qualifier("reminderSchedulerClient") SchedulerClient reminderSchedulerClient,
            ObjectProvider<JsonMapper> jsonMapper,
            ReminderProperties properties) {
        return new EventBridgeReminderTimer(
                reminderSchedulerClient,
                jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()),
                properties.queueArn(),
                properties.schedulerRoleArn());
    }

    @Bean
    SqsReminderHandler sqsReminderHandler(ObjectProvider<JsonMapper> jsonMapper, AlertReminderService service) {
        return new SqsReminderHandler(jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()), service);
    }

    @Bean
    SqsReminderPoller sqsReminderPoller(
            @Qualifier("reminderSqsClient") SqsClient reminderSqsClient,
            SqsReminderHandler sqsReminderHandler,
            ReminderProperties properties) {
        return new SqsReminderPoller(reminderSqsClient, sqsReminderHandler, properties);
    }

    private static void requireSettings(ReminderProperties properties) {
        require(properties.queueUrl(), "queue-url", "REMINDER_QUEUE_URL");
        require(properties.queueArn(), "queue-arn", "REMINDER_QUEUE_ARN");
        require(properties.schedulerRoleArn(), "scheduler-role-arn", "REMINDER_SCHEDULER_ROLE_ARN");
    }

    private static void require(String value, String key, String envVar) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "guardian.reminder.timer=eventbridge이면 guardian.reminder." + key + "(" + envVar + ")가 필요하다.");
        }
    }

    private static Optional<Region> resolveRegion(
            String configuredRegion, ObjectProvider<AwsProperties> awsPropertiesProvider) {
        if (configuredRegion != null && !configuredRegion.isBlank()) {
            return Optional.of(Region.of(configuredRegion.trim()));
        }
        AwsProperties awsProperties = awsPropertiesProvider.getIfAvailable();
        return awsProperties != null ? awsProperties.configuredRegion() : Optional.empty();
    }
}
