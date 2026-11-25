package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

class BedrockClientConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(AwsConfig.class, BedrockClientConfig.class);

    @Test
    void 기본값이면_Bedrock_클라이언트_빈이_없다() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(BedrockRuntimeClient.class);
            assertThat(context).doesNotHaveBean(BedrockAgentRuntimeClient.class);
        });
    }

    @Test
    void 활성화하면_리전과_타임아웃이_적용된_클라이언트_빈이_만들어진다() {
        runner.withPropertyValues(
                        "aws.bedrock.enabled=true",
                        "aws.region=ap-southeast-2",
                        "aws.bedrock.connect-timeout=4s",
                        "aws.bedrock.read-timeout=20s")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(BedrockRuntimeClient.class);
                    assertThat(context).hasSingleBean(BedrockAgentRuntimeClient.class);

                    BedrockRuntimeClient runtimeClient = context.getBean(BedrockRuntimeClient.class);
                    assertThat(runtimeClient.serviceClientConfiguration().region()).isEqualTo(Region.AP_SOUTHEAST_2);
                    assertThat(runtimeClient
                                    .serviceClientConfiguration()
                                    .overrideConfiguration()
                                    .apiCallAttemptTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(20)));
                    assertThat(runtimeClient
                                    .serviceClientConfiguration()
                                    .overrideConfiguration()
                                    .apiCallTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(24)));

                    BedrockAgentRuntimeClient agentRuntimeClient = context.getBean(BedrockAgentRuntimeClient.class);
                    assertThat(agentRuntimeClient.serviceClientConfiguration().region())
                            .isEqualTo(Region.AP_SOUTHEAST_2);
                    assertThat(agentRuntimeClient
                                    .serviceClientConfiguration()
                                    .overrideConfiguration()
                                    .apiCallAttemptTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(20)));
                    assertThat(agentRuntimeClient
                                    .serviceClientConfiguration()
                                    .overrideConfiguration()
                                    .apiCallTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(24)));
                });
    }

    @Test
    void aws_login_자격증명_지원을_위한_signin_모듈이_클래스패스에_있다() throws ClassNotFoundException {
        Class<?> factoryClass =
                Class.forName("software.amazon.awssdk.services.signin.auth.LoginProfileCredentialsProviderFactory");

        assertThat(factoryClass).isNotNull();
    }

    @Test
    void 테스트_기본_프로퍼티에서는_환경변수가_켜져_있어도_Bedrock과_Mantle_클라이언트가_비활성화된다() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(AwsConfig.class, BedrockClientConfig.class, MantleClientConfig.class)
                .withPropertyValues(
                        "AWS_BEDROCK_ENABLED=true",
                        "AWS_BEDROCK_MANTLE_ENABLED=true",
                        "AWS_REGION=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("aws.bedrock.enabled", Boolean.class))
                            .isFalse();
                    assertThat(context.getEnvironment().getProperty("aws.bedrock.mantle.enabled", Boolean.class))
                            .isFalse();
                    assertThat(context).doesNotHaveBean(BedrockRuntimeClient.class);
                    assertThat(context).doesNotHaveBean(BedrockAgentRuntimeClient.class);
                    assertThat(context).doesNotHaveBean("mantleRestClient");
                    assertThat(context).doesNotHaveBean(RestClient.class);
                });
    }
}
