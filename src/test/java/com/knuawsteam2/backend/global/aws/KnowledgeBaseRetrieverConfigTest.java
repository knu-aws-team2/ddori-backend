package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class KnowledgeBaseRetrieverConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AwsConfig.class, BedrockClientConfig.class, FakeKnowledgeBaseRetrieverConfig.class);

    @Test
    void Bedrock이_꺼져_있으면_Fake_검색기를_쓴다() {
        runner.run(context -> assertThat(context.getBean(KnowledgeBaseRetriever.class))
                .isInstanceOf(FakeKnowledgeBaseRetriever.class));
        runner.withPropertyValues("aws.bedrock.enabled=false")
                .run(context -> assertThat(context.getBean(KnowledgeBaseRetriever.class))
                        .isInstanceOf(FakeKnowledgeBaseRetriever.class));
    }

    @Test
    void Bedrock이_켜져_있으면_Bedrock_검색기를_쓴다() {
        runner.withPropertyValues(
                        "aws.bedrock.enabled=true",
                        "aws.bedrock.knowledge-base-id=KB1",
                        "aws.region=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(KnowledgeBaseRetriever.class);
                    assertThat(context.getBean(KnowledgeBaseRetriever.class))
                            .isInstanceOf(BedrockKnowledgeBaseRetriever.class);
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
