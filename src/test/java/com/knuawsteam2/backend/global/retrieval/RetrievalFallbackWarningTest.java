package com.knuawsteam2.backend.global.retrieval;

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

class RetrievalFallbackWarningTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(RetrievalFallbackWarning.class);
    private final Logger logger = (Logger) LoggerFactory.getLogger(RetrievalFallbackWarning.class);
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
    void Bedrock이_켜져_있는데_검색기가_fake면_경고한다() {
        runner.withPropertyValues("aws.bedrock.enabled=true").run(context -> {
            assertThat(warnings()).hasSize(1);
            assertThat(warnings().get(0)).contains("AI_RETRIEVAL_PROVIDER=bedrock");
        });
        runner.withPropertyValues("aws.bedrock.enabled=true", "ai.retrieval.provider=FAKE")
                .run(context -> assertThat(warnings()).hasSize(2));
    }

    @Test
    void 검색기가_bedrock이면_경고하지_않는다() {
        runner.withPropertyValues("aws.bedrock.enabled=true", "ai.retrieval.provider=bedrock")
                .run(context -> assertThat(warnings()).isEmpty());
    }

    @Test
    void Bedrock이_꺼져_있으면_경고하지_않는다() {
        runner.run(context -> assertThat(warnings()).isEmpty());
        runner.withPropertyValues("aws.bedrock.enabled=false")
                .run(context -> assertThat(warnings()).isEmpty());
    }
}
