package com.knuawsteam2.backend.global.aws;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClientBuilder;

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
                        .apiCallAttemptTimeout(properties.readTimeout())
                        .apiCallTimeout(properties.connectTimeout().plus(properties.readTimeout()))
                        .build());
        builder.region(regionResolver.resolveRequiredRegion());
        return builder.build();
    }
}
