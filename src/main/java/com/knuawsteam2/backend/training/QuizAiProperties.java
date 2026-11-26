package com.knuawsteam2.backend.training;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 훈련 문제 생성에 쓰는 모델과 생성 설정. 비워 두면 기본값을 쓴다. */
@ConfigurationProperties("ai.quiz")
public record QuizAiProperties(
        String model,
        String thinkingLevel,
        Integer maxOutputTokens,
        Double temperature,
        Integer maxPerType,
        Integer maxTotalQuestions) {

    static final String DEFAULT_MODEL = "gemini-4-hydrogen";
    static final String DEFAULT_THINKING_LEVEL = "low";
    static final int DEFAULT_MAX_OUTPUT_TOKENS = 8192;
    static final int DEFAULT_MAX_PER_TYPE = 4;
    static final int DEFAULT_MAX_TOTAL_QUESTIONS = 6;

    public QuizAiProperties {
        if (model == null || model.isBlank()) {
            model = DEFAULT_MODEL;
        }
        if (thinkingLevel == null) {
            thinkingLevel = DEFAULT_THINKING_LEVEL;
        } else if (thinkingLevel.isBlank()) {
            thinkingLevel = null;
        }
        maxOutputTokens = positive(maxOutputTokens, DEFAULT_MAX_OUTPUT_TOKENS, "max-output-tokens");
        maxPerType = positive(maxPerType, DEFAULT_MAX_PER_TYPE, "max-per-type");
        maxTotalQuestions = positive(maxTotalQuestions, DEFAULT_MAX_TOTAL_QUESTIONS, "max-total-questions");
    }

    private static int positive(Integer value, int defaultValue, String name) {
        if (value == null) {
            return defaultValue;
        }
        if (value <= 0) {
            throw new IllegalArgumentException("ai.quiz." + name + " 는 1 이상이어야 한다.");
        }
        return value;
    }
}
