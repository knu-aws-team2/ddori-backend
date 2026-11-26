package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class GuardrailDisabledWarningTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(GuardrailDisabledWarning.class);
    private final Logger logger = (Logger) LoggerFactory.getLogger(GuardrailDisabledWarning.class);
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attach() {
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
    }

    private List<String> warnings() {
        return appender.list.stream()
                .filter(e -> e.getLevel() == Level.WARN)
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }

    @Test
    void Guardrail_ID가_있는데_Bedrock_스위치가_없으면_경고한다() {
        runner.withPropertyValues("aws.bedrock.guardrails.easy-message.id=gr-123").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(warnings()).hasSize(1);
            assertThat(warnings().get(0)).contains("AWS_BEDROCK_ENABLED").doesNotContain("gr-123");
        });
    }

    @Test
    void Guardrail_ID가_있는데_Bedrock_스위치가_꺼져_있으면_경고한다() {
        runner.withPropertyValues("aws.bedrock.enabled=false", "aws.bedrock.guardrails.easy-message.id=gr-123")
                .run(context -> assertThat(warnings()).hasSize(1));
    }

    @Test
    void Guardrail_ID가_비어_있으면_경고하지_않는다() {
        runner.run(context -> assertThat(warnings()).isEmpty());
        runner.withPropertyValues("aws.bedrock.guardrails.easy-message.id=  ")
                .run(context -> assertThat(warnings()).isEmpty());
    }

    @Test
    void Q_A_Guardrail_ID만_있어도_Bedrock_스위치가_꺼져_있으면_경고한다() {
        runner.withPropertyValues("aws.bedrock.enabled=false", "aws.bedrock.guardrails.qa.id=qa-1")
                .run(context -> {
                    assertThat(warnings()).hasSize(1);
                    assertThat(warnings().get(0)).contains("AWS_BEDROCK_ENABLED").doesNotContain("qa-1");
                });
    }

    @Test
    void Bedrock_스위치가_켜져_있으면_이_설정은_로드되지_않는다() {
        runner.withPropertyValues("aws.bedrock.enabled=true", "aws.bedrock.guardrails.easy-message.id=gr-123")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(GuardrailDisabledWarning.class);
                    assertThat(warnings()).isEmpty();
                });
    }
}
