package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.ai.VertexAiConfig;
import com.knuawsteam2.backend.global.aws.AwsConfig;
import com.knuawsteam2.backend.global.aws.BedrockClientConfig;
import com.knuawsteam2.backend.global.aws.BedrockKnowledgeBaseRetriever;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.MapPropertySource;

class KnowledgeBaseRetrieverConfigTest {

    private static final String[] BEDROCK_ON = {
        "aws.bedrock.enabled=true", "aws.bedrock.knowledge-base-id=KB1", "aws.region=ap-southeast-2"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(
                    AwsConfig.class, BedrockClientConfig.class, VertexAiConfig.class, KnowledgeBaseRetrieverConfig.class);

    @Test
    void provider가_없고_Bedrock이_꺼져_있으면_Fake_검색기를_쓴다() {
        runner.run(context -> assertThat(context.getBean(KnowledgeBaseRetriever.class))
                .isInstanceOf(FakeKnowledgeBaseRetriever.class));
    }

    @Test
    void provider가_비어_있고_Bedrock이_켜져_있으면_Bedrock_검색기를_쓴다() {
        runner.withPropertyValues(BEDROCK_ON).withPropertyValues("ai.retrieval.provider=")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(KnowledgeBaseRetriever.class))
                            .isInstanceOf(BedrockKnowledgeBaseRetriever.class);
                });
    }

    @Test
    void provider가_없고_Bedrock이_켜져_있으면_Bedrock_검색기를_쓴다() {
        runner.withPropertyValues(BEDROCK_ON).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(KnowledgeBaseRetriever.class)).isInstanceOf(BedrockKnowledgeBaseRetriever.class);
        });
    }

    @Test
    void provider가_fake면_Fake_검색기를_쓴다() {
        runner.withPropertyValues("ai.retrieval.provider=fake")
                .run(context -> assertThat(context.getBean(KnowledgeBaseRetriever.class))
                        .isInstanceOf(FakeKnowledgeBaseRetriever.class));
    }

    @Test
    void provider가_bedrock이고_Bedrock이_켜져_있으면_Bedrock_검색기를_쓴다() {
        runner.withPropertyValues(BEDROCK_ON).withPropertyValues("ai.retrieval.provider=bedrock")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(KnowledgeBaseRetriever.class);
                    assertThat(context.getBean(KnowledgeBaseRetriever.class))
                            .isInstanceOf(BedrockKnowledgeBaseRetriever.class);
                });
    }

    @Test
    void provider가_BEDROCK_대문자여도_Bedrock_검색기를_쓴다() {
        runner.withPropertyValues(BEDROCK_ON).withPropertyValues("ai.retrieval.provider=BEDROCK")
                .run(context -> assertThat(context.getBean(KnowledgeBaseRetriever.class))
                        .isInstanceOf(BedrockKnowledgeBaseRetriever.class));
    }

    @Test
    void provider가_bedrock인데_Bedrock이_꺼져_있으면_서버가_뜨지_않는다() {
        runner.withPropertyValues("ai.retrieval.provider=bedrock").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("AWS_BEDROCK_ENABLED");
        });
    }

    @Test
    void Bedrock이_켜져_있어도_provider를_fake로_적으면_Fake_검색기를_쓴다() {
        runner.withPropertyValues(BEDROCK_ON).withPropertyValues("ai.retrieval.provider=fake").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(KnowledgeBaseRetriever.class);
            assertThat(context.getBean(KnowledgeBaseRetriever.class)).isInstanceOf(FakeKnowledgeBaseRetriever.class);
        });
    }

    @Test
    void provider가_memory이고_AI_PROVIDER가_vertex면_메모리_검색기와_색인_준비를_등록하고_호출은_하지_않는다() {
        runner.withPropertyValues("ai.retrieval.provider=memory", "ai.provider=vertex", "ai.vertex.project-id=p")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(KnowledgeBaseRetriever.class))
                            .isInstanceOf(InMemoryKnowledgeBaseRetriever.class);
                    assertThat(context).hasSingleBean(RetrievalWarmUp.class);
                });
    }

    @Test
    void provider가_memory인데_AI_PROVIDER가_fake면_서버가_뜨지_않는다() {
        runner.withPropertyValues("ai.retrieval.provider=memory", "ai.provider=fake").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("AI_PROVIDER=vertex");
        });
    }

    @Test
    void provider_값에_공백이_붙어도_메모리_검색기와_색인_준비를_등록한다() {
        // withPropertyValues 는 값 끝 공백을 지우므로, 환경변수처럼 공백이 그대로 남는 속성 소스를 쓴다.
        runner.withInitializer(context -> context.getEnvironment()
                        .getPropertySources()
                        .addFirst(new MapPropertySource("untrimmed", Map.of("ai.retrieval.provider", " memory "))))
                .withPropertyValues("ai.provider=vertex", "ai.vertex.project-id=p")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(KnowledgeBaseRetriever.class))
                            .isInstanceOf(InMemoryKnowledgeBaseRetriever.class);
                    assertThat(context).hasSingleBean(RetrievalWarmUp.class);
                });
    }

    @Test
    void 색인_준비는_provider와_상관없이_항상_등록한다() {
        runner.run(context -> assertThat(context).hasSingleBean(RetrievalWarmUp.class));
    }

    @Test
    void provider_오타면_서버가_뜨지_않는다() {
        runner.withPropertyValues("ai.retrieval.provider=memroy").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("bedrock, memory, fake");
        });
    }

    @Test
    void Fake_검색기는_질의와_상관없이_fake_출처의_고정_조각을_돌려준다() {
        FakeKnowledgeBaseRetriever fake = new FakeKnowledgeBaseRetriever();

        var chunks = fake.retrieve("아무거나");

        assertThat(chunks).hasSize(2);
        assertThat(chunks).allSatisfy(c -> {
            assertThat(c.sourceUri()).startsWith(FakeKnowledgeBaseRetriever.FAKE_SOURCE_PREFIX);
            assertThat(c.text().strip().length()).isGreaterThanOrEqualTo(10);
            assertThat(c.text()).doesNotContain("http", "source_url", "retrieved_at", "소관부서", "·", "—");
        });
        assertThat(fake.retrieve("다른 질의")).isEqualTo(chunks);
    }
}
