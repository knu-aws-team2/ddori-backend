package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

class MantleClientConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(AwsConfig.class, MantleClientConfig.class);

    @Test
    void 기본값이면_Mantle_RestClient_빈이_없다() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean("mantleRestClient");
            assertThat(context).doesNotHaveBean(RestClient.class);
        });
    }

    @Test
    void 활성화하고_baseUrl이_비어_있으면_리전으로_기본_주소를_조립한다() {
        assertThat(MantleClientConfig.resolveBaseUrl(" ", () -> Region.AP_SOUTHEAST_2))
                .isEqualTo("https://bedrock-mantle.ap-southeast-2.api.aws/v1");

        runner.withPropertyValues(
                        "aws.bedrock.mantle.enabled=true",
                        "aws.region=ap-southeast-2",
                        "aws.bedrock.mantle.api-key=test-key")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean("mantleRestClient");
                    assertThat(context).hasSingleBean(RestClient.class);
                });
    }

    @Test
    void baseUrl을_지정하면_앞뒤_공백을_제거해_그_주소를_쓴다() {
        String resolved = MantleClientConfig.resolveBaseUrl(
                " https://custom.example/openai/v1 ",
                () -> {
                    throw new AssertionError("baseUrl이 있으면 리전 공급자가 호출되면 안 된다.");
                });

        assertThat(resolved).isEqualTo("https://custom.example/openai/v1");

        AwsRegionResolver failingResolver = new AwsRegionResolver(new AwsProperties(null), () -> {
            throw new AssertionError("baseUrl과 apiKey가 모두 있으면 리전을 조회하면 안 된다.");
        });

        runner.withAllowBeanDefinitionOverriding(true)
                .withBean("awsRegionResolver", AwsRegionResolver.class, () -> failingResolver)
                .withPropertyValues(
                        "aws.bedrock.mantle.enabled=true",
                        "aws.bedrock.mantle.base-url= https://custom.example/openai/v1 ",
                        "aws.bedrock.mantle.api-key=test-key")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean("mantleRestClient");
                    assertThat(context).hasSingleBean(RestClient.class);
                });
    }

    @Test
    void baseUrl과_리전이_모두_없으면_기동에_실패한다() {
        AwsRegionResolver missingRegionResolver = new AwsRegionResolver(new AwsProperties(null), () -> null);

        runner.withAllowBeanDefinitionOverriding(true)
                .withBean("awsRegionResolver", AwsRegionResolver.class, () -> missingRegionResolver)
                .withPropertyValues("aws.bedrock.mantle.enabled=true")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalStateException.class)
                            .rootCause()
                            .hasMessageContaining("AWS_REGION");
                });
    }

    @Test
    void Mantle_활성화와_Bedrock_SDK_활성화는_서로_독립적이다() {
        new ApplicationContextRunner()
                .withUserConfiguration(AwsConfig.class, BedrockClientConfig.class, MantleClientConfig.class)
                .withPropertyValues(
                        "aws.bedrock.mantle.enabled=true",
                        "aws.region=ap-southeast-2",
                        "aws.bedrock.mantle.api-key=test-key")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean("mantleRestClient");
                    assertThat(context).doesNotHaveBean(BedrockRuntimeClient.class);
                    assertThat(context).doesNotHaveBean(BedrockAgentRuntimeClient.class);
                });
    }

    @Test
    void 수동_API_키가_없어도_리전이_있으면_토큰_생성기로_빈이_만들어진다() {
        runner.withPropertyValues(
                        "aws.bedrock.mantle.enabled=true",
                        "aws.region=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean("mantleRestClient");
                    assertThat(context).hasSingleBean(RestClient.class);
                });
    }
}
