package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class DisasterMessageSqsConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(DisasterMessageSqsConfig.class)
            .withBean(DisasterAlertService.class, () -> mock(DisasterAlertService.class))
            .withBean(Validator.class, () -> Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void 기본값이면_SQS_수신을_켜지_않는다() {
        runner.run(context -> assertThat(context).doesNotHaveBean(SqsDisasterMessagePoller.class));
    }

    @Test
    void 켰는데_큐_URL이_없으면_서버가_뜨지_않는다() {
        runner.withPropertyValues("disaster-message.sqs.enabled=true")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("queue-url"));
    }

    @Test
    void 대기_시간이_SQS_범위를_넘으면_서버가_뜨지_않는다() {
        runner.withPropertyValues(
                        "disaster-message.sqs.enabled=true",
                        "disaster-message.sqs.queue-url=https://sqs.example/q",
                        "disaster-message.sqs.wait-time=30s")
                .run(context -> assertThat(context).hasFailed());
    }
}
