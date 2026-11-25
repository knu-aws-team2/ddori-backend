package com.knuawsteam2.backend.global.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class VertexAiConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(VertexAiConfig.class);

    @Test
    void provider가_vertex가_아니면_빈이_없다() {
        runner.withPropertyValues("ai.provider=fake").run(context -> {
            assertThat(context).doesNotHaveBean(VertexAiClient.class);
            assertThat(context).doesNotHaveBean(VertexAccessTokenProvider.class);
        });
    }

    @Test
    void provider가_없고_키가_비어도_뜬다() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(VertexAiClient.class);
        });
    }

    @Test
    void provider가_vertex이고_키가_비어도_뜬다() {
        runner.withPropertyValues("ai.provider=vertex").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(VertexAiClient.class);
        });
    }

    @Test
    void 깨진_키면_기동에_실패한다() {
        runner.withPropertyValues("ai.vertex.credentials-base64=not-base64!!").run(context -> {
            assertThat(context).hasFailed();
            // 원인 예외를 cause로 달기 때문에 가장 깊은 원인이 아니라 사슬 안의 우리 예외를 찾는다.
            assertThat(context.getStartupFailure())
                    .hasMessageContaining("AI_VERTEX_CREDENTIALS_BASE64")
                    .extracting(t -> {
                        Throwable cur = t;
                        while (cur != null && !(cur instanceof IllegalStateException
                                && String.valueOf(cur.getMessage()).startsWith("AI_VERTEX_CREDENTIALS_BASE64"))) {
                            cur = cur.getCause();
                        }
                        return cur;
                    })
                    .isInstanceOf(IllegalStateException.class);
        });
    }
}
