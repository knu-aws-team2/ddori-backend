package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class QuestionGeneratorConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(QuestionGeneratorConfig.class)
            .withBean(VertexAiClient.class, () -> mock(VertexAiClient.class));

    @Test
    void 공급자를_정하지_않으면_Vertex_생성기다() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(QuestionGenerator.class);
            assertThat(context).hasSingleBean(VertexQuestionGenerator.class);
        });
    }

    @Test
    void 공급자가_vertex면_Vertex_생성기다() {
        runner.withPropertyValues("ai.provider=vertex").run(context ->
                assertThat(context).hasSingleBean(VertexQuestionGenerator.class));
    }

    @Test
    void 공급자가_fake면_가짜_생성기다() {
        runner.withPropertyValues("ai.provider=fake").run(context -> {
            assertThat(context).hasSingleBean(FakeQuestionGenerator.class);
            assertThat(context).doesNotHaveBean(VertexQuestionGenerator.class);
        });
    }

    @Test
    void 공급자가_gemini면_생성기_빈이_없다() {
        runner.withPropertyValues("ai.provider=gemini").run(context ->
                assertThat(context).doesNotHaveBean(QuestionGenerator.class));
    }
}
