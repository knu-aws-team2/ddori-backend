package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.ai.VertexAiConfig;
import com.knuawsteam2.backend.global.aws.AwsConfig;
import com.knuawsteam2.backend.global.aws.BedrockClientConfig;
import com.knuawsteam2.backend.global.aws.BedrockKnowledgeBaseRetriever;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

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
    void provider가_허용_밖이면_서버가_뜨지_않는다() {
        runner.withPropertyValues("ai.retrieval.provider=vertex").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("bedrock, fake");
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
