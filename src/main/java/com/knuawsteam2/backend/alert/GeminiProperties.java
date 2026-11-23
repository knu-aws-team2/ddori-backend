package com.knuawsteam2.backend.alert;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 쉬운 말 변환 외부 호출 설정. 키, 모델, 주소는 환경변수로 받는다.
 */
@ConfigurationProperties("ai.gemini")
public record GeminiProperties(
        String apiKey,
        String model,
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout,
        Duration retryDelay) {

    static final String DEFAULT_MODEL = "gemini-2.5-flash";

    public GeminiProperties {
        if (model == null || model.isBlank()) {
            model = DEFAULT_MODEL;
        }
    }

    /** 로그나 예외 메시지에 키가 찍히지 않도록 키만 가린다. */
    @Override
    public String toString() {
        String maskedKey = apiKey == null || apiKey.isBlank() ? "" : "[PROTECTED]";
        return "GeminiProperties[apiKey=" + maskedKey + ", model=" + model + ", baseUrl=" + baseUrl
                + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout
                + ", retryDelay=" + retryDelay + "]";
    }
}
