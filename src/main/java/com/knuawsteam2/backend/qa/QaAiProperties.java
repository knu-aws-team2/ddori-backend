package com.knuawsteam2.backend.qa;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 질문 답변(Q&A)에 쓰는 모델과 생성, 근거 선택 설정. 비워 두면 기본값을 쓴다. */
@ConfigurationProperties("ai.qa")
public record QaAiProperties(
        String model,
        String thinkingLevel,
        Double temperature,
        Integer maxOutputTokens,
        Double minScore,
        Integer maxQuoteLength,
        Integer maxQuotes,
        Integer maxQuotesPerSource,
        Integer maxAnswerLength) {

    static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    static final String DEFAULT_THINKING_LEVEL = "minimal";
    static final double DEFAULT_TEMPERATURE = 0.2;
    static final int DEFAULT_MAX_OUTPUT_TOKENS = 1024;
    /** Bedrock Knowledge Base 점수 기준이다. #86에서 재난 질문 1위 점수가 모두 0.68 이상이라 0.5로 둔다. 상관없는 질문도 0.62~0.99가 나와 점수로는 가르지 못한다. */
    static final double DEFAULT_MIN_SCORE = 0.5;
    static final int DEFAULT_MAX_QUOTE_LENGTH = 120;
    static final int DEFAULT_MAX_QUOTES = 3;
    static final int DEFAULT_MAX_QUOTES_PER_SOURCE = 2;
    static final int DEFAULT_MAX_ANSWER_LENGTH = 200;

    public QaAiProperties {
        if (model == null || model.isBlank()) {
            model = DEFAULT_MODEL;
        }
        if (thinkingLevel == null) {
            thinkingLevel = DEFAULT_THINKING_LEVEL;
        } else if (thinkingLevel.isBlank()) {
            thinkingLevel = null;
        }
        if (temperature == null) {
            temperature = DEFAULT_TEMPERATURE;
        }
        if (minScore == null) {
            minScore = DEFAULT_MIN_SCORE;
        } else if (minScore.isNaN() || minScore < 0 || minScore > 1) {
            throw new IllegalArgumentException("ai.qa.min-score 는 0 이상 1 이하여야 한다.");
        }
        maxOutputTokens = positive(maxOutputTokens, DEFAULT_MAX_OUTPUT_TOKENS, "max-output-tokens");
        maxQuoteLength = positive(maxQuoteLength, DEFAULT_MAX_QUOTE_LENGTH, "max-quote-length");
        maxQuotes = positive(maxQuotes, DEFAULT_MAX_QUOTES, "max-quotes");
        maxQuotesPerSource = positive(maxQuotesPerSource, DEFAULT_MAX_QUOTES_PER_SOURCE, "max-quotes-per-source");
        maxAnswerLength = positive(maxAnswerLength, DEFAULT_MAX_ANSWER_LENGTH, "max-answer-length");
    }

    private static int positive(Integer value, int defaultValue, String name) {
        if (value == null) {
            return defaultValue;
        }
        if (value <= 0) {
            throw new IllegalArgumentException("ai.qa." + name + " 는 1 이상이어야 한다.");
        }
        return value;
    }
}
