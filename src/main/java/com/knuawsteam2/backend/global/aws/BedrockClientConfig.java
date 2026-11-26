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
    KnowledgeBaseRetriever knowledgeBaseRetriever(
            BedrockAgentRuntimeClient bedrockAgentRuntimeClient, AwsBedrockProperties properties) {
        return new BedrockKnowledgeBaseRetriever(bedrockAgentRuntimeClient, properties.knowledgeBaseId());
    }

    @Bean
    @Conditional(GuardrailIdPresent.class)
    BedrockRuntimeClient bedrockRuntimeClient(
            AwsBedrockProperties properties,
            AwsRegionResolver regionResolver,
            AwsCredentialsProvider credentialsProvider) {
        if (properties.guardrailVersion() == null || properties.guardrailVersion().isBlank()) {
            throw new IllegalStateException(
                    "aws.bedrock.guardrail-id가 있으면 aws.bedrock.guardrail-version(GUARDRAIL_VERSION)도 필요하다.");
        }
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
            BedrockRuntimeClient bedrockRuntimeClient, AwsBedrockProperties properties) {
        return new BedrockGuardrailClient(
                bedrockRuntimeClient, properties.guardrailId(), properties.guardrailVersion());
    }

    /** guardrail-id가 비어 있으면 Guardrail 관련 빈을 만들지 않고 알린다. */
    static class GuardrailIdPresent implements Condition {

        private static final Logger log = LoggerFactory.getLogger(GuardrailIdPresent.class);

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String id = context.getEnvironment().getProperty("aws.bedrock.guardrail-id");
            if (id == null || id.isBlank()) {
                log.warn("GUARDRAIL_ID가 비어 있어 Guardrail 검사를 건너뛴다.");
                return false;
            }
            return true;
        }
    }
}
