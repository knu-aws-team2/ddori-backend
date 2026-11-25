package com.knuawsteam2.backend.global.aws;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClientBuilder;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClientBuilder;

/**
 * {@code aws.bedrock.enabled=true}일 때만 Bedrock Runtime과 Bedrock Agent Runtime 클라이언트를 등록한다.
 * 기본은 꺼져 있어서 로컬과 테스트는 AWS 없이 뜬다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "aws.bedrock", name = "enabled", havingValue = "true")
public class BedrockClientConfig {

    @Bean
    BedrockRuntimeClient bedrockRuntimeClient(
            AwsBedrockProperties properties,
            AwsRegionResolver regionResolver,
            AwsCredentialsProvider credentialsProvider) {
        BedrockRuntimeClientBuilder builder = BedrockRuntimeClient.builder()
                .credentialsProvider(credentialsProvider)
                .overrideConfiguration(createOverrideConfiguration(properties));
        regionResolver.configuredRegion().ifPresent(builder::region);
        return builder.build();
    }

    @Bean
    BedrockAgentRuntimeClient bedrockAgentRuntimeClient(
            AwsBedrockProperties properties,
            AwsRegionResolver regionResolver,
            AwsCredentialsProvider credentialsProvider) {
        BedrockAgentRuntimeClientBuilder builder = BedrockAgentRuntimeClient.builder()
                .credentialsProvider(credentialsProvider)
                .overrideConfiguration(createOverrideConfiguration(properties));
        regionResolver.configuredRegion().ifPresent(builder::region);
        return builder.build();
    }

    private static ClientOverrideConfiguration createOverrideConfiguration(AwsBedrockProperties properties) {
        return ClientOverrideConfiguration.builder()
                .apiCallAttemptTimeout(properties.readTimeout())
                .apiCallTimeout(properties.connectTimeout().plus(properties.readTimeout()))
                .build();
    }
}
