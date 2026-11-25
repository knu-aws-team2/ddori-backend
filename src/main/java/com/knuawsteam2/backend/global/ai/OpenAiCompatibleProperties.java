package com.knuawsteam2.backend.global.ai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OpenAI 호환 API(OpenRouter, Vercel AI Gateway, Bedrock Mantle 등) 공통 연결 설정.
 * 모델 ID와 추론 수준은 기능마다 다르게 쓰므로 여기에 두지 않고 각 기능이 요청에 넣는다.
 */
@ConfigurationProperties("ai.openai-compatible")
public record OpenAiCompatibleProperties(
        boolean enabled,
        String baseUrl,
        String apiKey,
        Duration connectTimeout,
        Duration readTimeout) {

    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    public static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(30);

    public OpenAiCompatibleProperties {
        if (connectTimeout == null) {
            connectTimeout = DEFAULT_CONNECT_TIMEOUT;
        }
        if (readTimeout == null) {
            readTimeout = DEFAULT_READ_TIMEOUT;
        }
        if (connectTimeout.isZero() || connectTimeout.isNegative()) {
            throw new IllegalArgumentException("ai.openai-compatible.connect-timeout은 0보다 커야 한다.");
        }
        if (readTimeout.isZero() || readTimeout.isNegative()) {
            throw new IllegalArgumentException("ai.openai-compatible.read-timeout은 0보다 커야 한다.");
        }
    }

    /** 로그나 예외 메시지에 키가 찍히지 않도록 키만 가린다. */
    @Override
    public String toString() {
        String maskedKey = apiKey == null || apiKey.isBlank() ? "" : "[PROTECTED]";
        return "OpenAiCompatibleProperties[enabled=" + enabled + ", baseUrl=" + baseUrl + ", apiKey=" + maskedKey
                + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout + "]";
    }
}
