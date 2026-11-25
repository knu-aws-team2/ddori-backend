package com.knuawsteam2.backend.alert;

import jakarta.validation.Validator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code disaster-message.sqs.enabled=true}일 때만 SQS 수신을 켠다. 기본은 꺼져 있어서 로컬과 테스트는 AWS 없이 돈다.
 * 자격 증명은 AWS SDK 기본 방식으로 찾는다. EC2에서는 인스턴스 역할(IAM Role)을 쓴다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "disaster-message.sqs", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(DisasterMessageSqsProperties.class)
public class DisasterMessageSqsConfig {

    @Bean
    SqsClient disasterMessageSqsClient(DisasterMessageSqsProperties properties) {
        if (properties.queueUrl() == null || properties.queueUrl().isBlank()) {
            throw new IllegalStateException(
                    "disaster-message.sqs.enabled=true이면 disaster-message.sqs.queue-url(DISASTER_SQS_QUEUE_URL)이 필요하다.");
        }
        SqsClientBuilder builder = SqsClient.builder();
        if (properties.region() != null && !properties.region().isBlank()) {
            builder.region(Region.of(properties.region()));
        }
        return builder.build();
    }

    @Bean
    SqsDisasterMessageHandler sqsDisasterMessageHandler(
            ObjectProvider<JsonMapper> jsonMapper, Validator validator, DisasterAlertService disasterAlertService) {
        return new SqsDisasterMessageHandler(
                jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()), validator, disasterAlertService);
    }

    @Bean
    SqsDisasterMessagePoller sqsDisasterMessagePoller(
            @Qualifier("disasterMessageSqsClient") SqsClient disasterMessageSqsClient,
            SqsDisasterMessageHandler sqsDisasterMessageHandler,
            DisasterMessageSqsProperties properties) {
        return new SqsDisasterMessagePoller(disasterMessageSqsClient, sqsDisasterMessageHandler, properties);
    }
}
