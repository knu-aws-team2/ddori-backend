package com.knuawsteam2.backend.global.ai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Vertex AI 공통 연결 설정. 모델 ID와 추론 수준은 쓰는 기능이 요청에 넣는다. */
@ConfigurationProperties("ai.vertex")
public record VertexAiProperties(
        String projectId,
        String location,
        String baseUrl,
        String credentialsBase64,
        Duration connectTimeout,
        Duration readTimeout,
        Duration retryDelay) {

    public static final String DEFAULT_LOCATION = "global";
    public static final String DEFAULT_BASE_URL = "https://aiplatform.googleapis.com";
    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(30);
    public static final Duration DEFAULT_RETRY_DELAY = Duration.ofSeconds(1);

    public VertexAiProperties {
        if (location == null) {
            location = DEFAULT_LOCATION;
        }
        if (baseUrl == null) {
            baseUrl = DEFAULT_BASE_URL;
        }
        if (connectTimeout == null) {
            connectTimeout = DEFAULT_CONNECT_TIMEOUT;
        }
        if (readTimeout == null) {
            readTimeout = DEFAULT_READ_TIMEOUT;
        }
        if (retryDelay == null) {
            retryDelay = DEFAULT_RETRY_DELAY;
        }
        if (connectTimeout.isZero() || connectTimeout.isNegative()) {
            throw new IllegalArgumentException("ai.vertex.connect-timeout은 0보다 커야 한다.");
        }
        if (readTimeout.isZero() || readTimeout.isNegative()) {
            throw new IllegalArgumentException("ai.vertex.read-timeout은 0보다 커야 한다.");
        }
        if (retryDelay.isNegative()) {
            throw new IllegalArgumentException("ai.vertex.retry-delay는 음수일 수 없다.");
        }
    }

    /** 로그나 예외 메시지에 서비스 계정 키가 찍히지 않도록 키만 가린다. */
    @Override
    public String toString() {
        String masked = credentialsBase64 == null || credentialsBase64.isBlank() ? "" : "[PROTECTED]";
        return "VertexAiProperties[projectId=" + projectId + ", location=" + location + ", baseUrl=" + baseUrl
                + ", credentialsBase64=" + masked + ", connectTimeout=" + connectTimeout
                + ", readTimeout=" + readTimeout + ", retryDelay=" + retryDelay + "]";
    }
}
