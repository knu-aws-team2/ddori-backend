package com.knuawsteam2.backend.global.aws;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

class BedrockClientConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(AwsConfig.class, BedrockClientConfig.class);

    @Test
    void 기본값이면_Knowledge_Base_검색_클라이언트_빈이_없다() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(BedrockAgentRuntimeClient.class);
        });
    }

    @Test
    void 꺼져_있으면_Bedrock_설정값이_잘못돼도_기동에_실패하지_않는다() {
        runner.withPropertyValues("aws.bedrock.enabled=false", "aws.bedrock.attempt-timeout=0s")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(AwsBedrockProperties.class);
                });
    }

    @Test
    void 활성화하면_리전과_타임아웃이_적용된_클라이언트_빈이_만들어진다() {
        runner.withPropertyValues(
                        "aws.bedrock.enabled=true",
                        "aws.bedrock.knowledge-base-id=KB12345678",
                        "aws.region=ap-southeast-2",
                        "aws.bedrock.attempt-timeout=8s",
                        "aws.bedrock.total-timeout=20s")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    BedrockAgentRuntimeClient client = context.getBean(BedrockAgentRuntimeClient.class);
                    assertThat(client.serviceClientConfiguration().region()).isEqualTo(Region.AP_SOUTHEAST_2);
                    assertThat(client.serviceClientConfiguration().overrideConfiguration().apiCallAttemptTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(8)));
                    assertThat(client.serviceClientConfiguration().overrideConfiguration().apiCallTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(20)));
                });
    }

    @Test
    void 켜고_Guardrail_ID가_있으면_Runtime_클라이언트와_Guardrail_검사기_빈이_만들어진다() {
        runner.withPropertyValues(
                        "aws.bedrock.enabled=true",
                        "aws.bedrock.knowledge-base-id=KB12345678",
                        "aws.bedrock.guardrail-id=gr-123",
                        "aws.bedrock.guardrail-version=1",
                        "aws.region=ap-southeast-2",
                        "aws.bedrock.attempt-timeout=8s",
                        "aws.bedrock.total-timeout=20s")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(BedrockGuardrailClient.class);
                    BedrockRuntimeClient client = context.getBean(BedrockRuntimeClient.class);
                    assertThat(client.serviceClientConfiguration().region()).isEqualTo(Region.AP_SOUTHEAST_2);
                    assertThat(client.serviceClientConfiguration().overrideConfiguration().apiCallAttemptTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(8)));
                    assertThat(client.serviceClientConfiguration().overrideConfiguration().apiCallTimeout())
                            .isEqualTo(Optional.of(Duration.ofSeconds(20)));
                });
    }

    @Test
    void Guardrail_ID가_비어_있으면_Guardrail_검사기_빈이_없다() {
        runner.withPropertyValues(
                        "aws.bedrock.enabled=true",
                        "aws.bedrock.knowledge-base-id=KB12345678",
                        "aws.bedrock.guardrail-id= ",
                        "aws.region=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(BedrockGuardrailClient.class);
                });
    }

    @Test
    void Guardrail_ID는_있는데_버전이_비어_있으면_기동에_실패한다() {
        runner.withPropertyValues(
                        "aws.bedrock.enabled=true",
                        "aws.bedrock.knowledge-base-id=KB12345678",
                        "aws.bedrock.guardrail-id=gr-123",
                        "aws.bedrock.guardrail-version= ",
                        "aws.region=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessageContaining("GUARDRAIL_VERSION");
                });
    }

    @Test
    void 꺼져_있으면_Guardrail_관련_빈이_없다() {
        runner.withPropertyValues("aws.bedrock.guardrail-id=gr-123", "aws.region=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(BedrockRuntimeClient.class);
                    assertThat(context).doesNotHaveBean(BedrockGuardrailClient.class);
                });
    }

    @Test
    void 켰는데_리전을_찾을_수_없으면_안내_오류로_기동에_실패한다() {
        AwsRegionResolver missingRegionResolver = new AwsRegionResolver(new AwsProperties(null), () -> null);

        runner.withAllowBeanDefinitionOverriding(true)
                .withBean("awsRegionResolver", AwsRegionResolver.class, () -> missingRegionResolver)
                .withPropertyValues("aws.bedrock.enabled=true", "aws.bedrock.knowledge-base-id=KB12345678")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessageContaining("AWS_REGION");
                });
    }

    @Test
    void 켰는데_Knowledge_Base_ID가_비어_있으면_기동에_실패한다() {
        runner.withPropertyValues("aws.bedrock.enabled=true", "aws.region=ap-southeast-2", "aws.bedrock.knowledge-base-id= ")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessageContaining("KNOWLEDGE_BASE_ID");
                });
    }

    @Test
    void Knowledge_Base_ID는_앞뒤_공백을_제거해_설정_객체로_노출한다() {
        runner.withPropertyValues(
                        "aws.bedrock.enabled=true",
                        "aws.region=ap-southeast-2",
                        "aws.bedrock.knowledge-base-id= KB12345678 ")
                .run(context -> assertThat(context.getBean(AwsBedrockProperties.class).knowledgeBaseId())
                        .isEqualTo("KB12345678"));
    }

    @Test
    void aws_login_자격증명_지원을_위한_signin_모듈이_클래스패스에_있다() throws ClassNotFoundException {
        Class<?> factoryClass =
                Class.forName("software.amazon.awssdk.services.signin.auth.LoginProfileCredentialsProviderFactory");

        assertThat(factoryClass).isNotNull();
    }

    // .env 처럼 application.yml 의 ${AWS_BEDROCK_ENABLED:false} 자리를 채우는 값보다 테스트 설정이 우선한다는 것만 확인한다.
    // 실제 OS 환경변수는 aws.bedrock.enabled 에 바로 묶여 테스트 설정보다 우선하므로, 테스트를 돌릴 때는 켜 두지 않는다.
    @Test
    void 테스트_기본_프로퍼티는_application_yml_자리표시자로_켠_스위치보다_우선해_클라이언트를_끈다() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(AwsConfig.class, BedrockClientConfig.class)
                .withPropertyValues("AWS_BEDROCK_ENABLED=true", "AWS_REGION=ap-southeast-2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("aws.bedrock.enabled", Boolean.class))
                            .isFalse();
                    assertThat(context).doesNotHaveBean(BedrockAgentRuntimeClient.class);
                });
    }
}
