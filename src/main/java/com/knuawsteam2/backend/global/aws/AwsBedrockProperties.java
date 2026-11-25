package com.knuawsteam2.backend.global.aws;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AWS Bedrock 및 Mantle 클라이언트 공통 설정. 기본은 꺼져 있어서 로컬과 테스트는 AWS 없이 뜬다.
 */
@ConfigurationProperties("aws.bedrock")
public record AwsBedrockProperties(
        boolean enabled,
        Duration connectTimeout,
        Duration readTimeout,
        MantleProperties mantle) {

    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(25);

    public AwsBedrockProperties {
        if (connectTimeout == null) {
            connectTimeout = DEFAULT_CONNECT_TIMEOUT;
        }
        if (readTimeout == null) {
            readTimeout = DEFAULT_READ_TIMEOUT;
        }
        if (mantle == null) {
            mantle = new MantleProperties(false, null, null, MantleProperties.DEFAULT_TOKEN_EXPIRY);
        }
        if (connectTimeout.isZero() || connectTimeout.isNegative()) {
            throw new IllegalArgumentException("aws.bedrock.connect-timeout은 0보다 커야 한다.");
        }
        if (readTimeout.isZero() || readTimeout.isNegative()) {
            throw new IllegalArgumentException("aws.bedrock.read-timeout은 0보다 커야 한다.");
        }
    }

    /**
     * Bedrock Mantle(OpenAI 호환 엔드포인트) 설정. API 키는 로그나 예외 메시지에 노출하지 않는다.
     */
    public record MantleProperties(
            boolean enabled,
            String baseUrl,
            String apiKey,
            Duration tokenExpiry) {

        public static final Duration DEFAULT_TOKEN_EXPIRY = Duration.ofMinutes(15);
        public static final Duration MAX_TOKEN_EXPIRY = Duration.ofHours(12);

        public MantleProperties {
            if (tokenExpiry == null) {
                tokenExpiry = DEFAULT_TOKEN_EXPIRY;
            }
            if (tokenExpiry.isZero() || tokenExpiry.isNegative() || tokenExpiry.compareTo(MAX_TOKEN_EXPIRY) > 0) {
                throw new IllegalArgumentException(
                        "aws.bedrock.mantle.token-expiry는 0보다 크고 12시간 이하여야 한다.");
            }
        }

        /** 로그나 예외 메시지에 API 키가 찍히지 않도록 마스킹한다. */
        @Override
        public String toString() {
            String maskedKey = apiKey == null || apiKey.isBlank() ? "" : "[PROTECTED]";
            return "MantleProperties[enabled=" + enabled + ", baseUrl=" + baseUrl
                    + ", apiKey=" + maskedKey + ", tokenExpiry=" + tokenExpiry + "]";
        }
    }
}
