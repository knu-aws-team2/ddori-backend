package com.knuawsteam2.backend.global.aws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClientBuilder;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClientBuilder;

/**
 * {@code aws.bedrock.enabled=true}일 때만 Knowledge Bases 검색({@code Retrieve})용 Bedrock Agent Runtime 클라이언트를 등록한다.
 * 기본은 꺼져 있어서 로컬과 테스트는 AWS 없이 뜬다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "aws.bedrock", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(AwsBedrockProperties.class)
public class BedrockClientConfig {

    private static final Logger log = LoggerFactory.getLogger(BedrockClientConfig.class);

    /** 시작할 때 Guardrail이 빈 기능마다 한 줄씩 알린다. 빈 기능은 검사를 건너뛴다. */
    BedrockClientConfig(AwsBedrockProperties properties) {
        if (!properties.guardrails().easyMessage().configured()) {
            log.warn("EASY_MESSAGE_GUARDRAIL_ID가 비어 있어 쉬운 말 변환 Guardrail 검사를 건너뛴다.");
        }
        if (!properties.guardrails().qa().configured()) {
            log.warn("QA_GUARDRAIL_ID가 비어 있어 Q&A Guardrail 검사를 건너뛴다.");
        }
    }

    @Bean
    BedrockAgentRuntimeClient bedrockAgentRuntimeClient(
            AwsBedrockProperties properties,
            AwsRegionResolver regionResolver,
            AwsCredentialsProvider credentialsProvider) {
        if (properties.knowledgeBaseId() == null || properties.knowledgeBaseId().isBlank()) {
            throw new IllegalStateException(
                    "aws.bedrock.enabled=true이면 aws.bedrock.knowledge-base-id(KNOWLEDGE_BASE_ID)가 필요하다.");
        }
        BedrockAgentRuntimeClientBuilder builder = BedrockAgentRuntimeClient.builder()
                .credentialsProvider(credentialsProvider)
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallAttemptTimeout(properties.attemptTimeout())
                        .apiCallTimeout(properties.totalTimeout())
                        .build());
        builder.region(regionResolver.resolveRequiredRegion());
        return builder.build();
    }

    @Bean
    @Conditional(GuardrailIdPresent.class)
    BedrockRuntimeClient bedrockRuntimeClient(
            AwsBedrockProperties properties,
            AwsRegionResolver regionResolver,
            AwsCredentialsProvider credentialsProvider) {
        BedrockRuntimeClientBuilder builder = BedrockRuntimeClient.builder()
                .credentialsProvider(credentialsProvider)
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallAttemptTimeout(properties.attemptTimeout())
                        .apiCallTimeout(properties.totalTimeout())
                        .build());
        builder.region(regionResolver.resolveRequiredRegion());
        return builder.build();
    }

    @Bean
    @Conditional(GuardrailIdPresent.class)
    BedrockGuardrailClient bedrockGuardrailClient(
            BedrockRuntimeClient bedrockRuntimeClient) {
        return new BedrockGuardrailClient(bedrockRuntimeClient);
    }

    /** easy-message나 qa 중 하나라도 Guardrail ID가 있으면 Guardrail 관련 빈을 만든다. */
    static class GuardrailIdPresent implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return hasText(context, "aws.bedrock.guardrails.easy-message.id")
                    || hasText(context, "aws.bedrock.guardrails.qa.id");
        }

        private static boolean hasText(ConditionContext context, String key) {
            String value = context.getEnvironment().getProperty(key);
            return value != null && !value.isBlank();
        }
    }
}
