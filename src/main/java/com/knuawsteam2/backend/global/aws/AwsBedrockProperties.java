package com.knuawsteam2.backend.global.aws;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bedrock Knowledge Bases 검색 클라이언트 설정. 기본은 꺼져 있어서 로컬과 테스트는 AWS 없이 뜬다.
 * 지식 베이스 ID는 검색(Retrieve)을 부르는 기능(#38, #44)이 공통으로 쓴다.
 */
@ConfigurationProperties("aws.bedrock")
public record AwsBedrockProperties(
        boolean enabled,
        String knowledgeBaseId,
        Duration connectTimeout,
        Duration readTimeout) {

    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(25);

    public AwsBedrockProperties {
        if (knowledgeBaseId != null) {
            knowledgeBaseId = knowledgeBaseId.trim();
        }
        if (connectTimeout == null) {
            connectTimeout = DEFAULT_CONNECT_TIMEOUT;
        }
        if (readTimeout == null) {
            readTimeout = DEFAULT_READ_TIMEOUT;
        }
        if (connectTimeout.isZero() || connectTimeout.isNegative()) {
            throw new IllegalArgumentException("aws.bedrock.connect-timeout은 0보다 커야 한다.");
        }
        if (readTimeout.isZero() || readTimeout.isNegative()) {
            throw new IllegalArgumentException("aws.bedrock.read-timeout은 0보다 커야 한다.");
        }
    }
}
