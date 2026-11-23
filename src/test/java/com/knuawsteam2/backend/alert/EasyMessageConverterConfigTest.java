package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class EasyMessageConverterConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(EasyMessageConverterConfig.class)
            .withPropertyValues(
                    "ai.gemini.model=m",
                    "ai.gemini.base-url=http://x",
                    "ai.gemini.connect-timeout=3s",
                    "ai.gemini.read-timeout=10s",
                    "ai.gemini.retry-delay=1s");

    @Test
    void 공급자를_정하지_않으면_키가_없어도_Gemini_변환기가_만들어진다() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(EasyMessageConverter.class);
            assertThat(context).hasSingleBean(GeminiEasyMessageConverter.class);
        });
    }

    @Test
    void 공급자가_fake면_가짜_변환기가_만들어진다() {
        runner.withPropertyValues("ai.provider=fake").run(context -> {
            assertThat(context).hasSingleBean(FakeEasyMessageConverter.class);
            assertThat(context).doesNotHaveBean(GeminiEasyMessageConverter.class);
        });
    }

    @Test
    void 모르는_공급자면_변환기_빈이_없다() {
        runner.withPropertyValues("ai.provider=oops").run(context ->
                assertThat(context).doesNotHaveBean(EasyMessageConverter.class));
    }
}
