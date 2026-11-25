package com.knuawsteam2.backend.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 쉬운 말 변환에 쓰는 모델과 생성 설정. 비워 두면 기본값을 쓴다. */
@ConfigurationProperties("ai.easy-message")
public record EasyMessageAiProperties(
        String model,
        String thinkingLevel,
        Integer maxOutputTokens,
        Double temperature) {

    static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    static final String DEFAULT_THINKING_LEVEL = "minimal";
    static final int DEFAULT_MAX_OUTPUT_TOKENS = 2048;
    static final double DEFAULT_TEMPERATURE = 0.2;

    public EasyMessageAiProperties {
        if (model == null || model.isBlank()) {
            model = DEFAULT_MODEL;
        }
        if (thinkingLevel == null) {
            thinkingLevel = DEFAULT_THINKING_LEVEL;
        } else if (thinkingLevel.isBlank()) {
            thinkingLevel = null;
        }
        if (maxOutputTokens == null) {
            maxOutputTokens = DEFAULT_MAX_OUTPUT_TOKENS;
        } else if (maxOutputTokens <= 0) {
            throw new IllegalArgumentException("ai.easy-message.max-output-tokens 는 1 이상이어야 한다.");
        }
        if (temperature == null) {
            temperature = DEFAULT_TEMPERATURE;
        }
    }
}
