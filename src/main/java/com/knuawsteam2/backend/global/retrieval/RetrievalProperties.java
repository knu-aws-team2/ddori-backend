package com.knuawsteam2.backend.global.retrieval;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 근거 검색 구현 선택과 메모리 검색기 설정. 비워 두면 기본값을 쓴다. */
@ConfigurationProperties("ai.retrieval")
public record RetrievalProperties(String provider, Memory memory) {

    static final String DEFAULT_PROVIDER = "fake";
    private static final Set<String> PROVIDERS = Set.of("bedrock", "memory", "fake");

    public RetrievalProperties {
        if (provider == null || provider.isBlank()) {
            provider = DEFAULT_PROVIDER;
        } else {
            provider = provider.strip().toLowerCase(Locale.ROOT);
        }
        if (!PROVIDERS.contains(provider)) {
            throw new IllegalArgumentException("ai.retrieval.provider 는 bedrock, memory, fake 중 하나여야 한다.");
        }
        if (memory == null) {
            memory = new Memory(null, null, null, null, null, null);
        }
    }

    /** 메모리 검색기 설정. {@code embeddingLocation}이 null이면 {@code ai.vertex.location}을 쓴다. */
    public record Memory(
            String embeddingModel,
            String embeddingLocation,
            Integer dimensions,
            Integer maxResults,
            Double minScore,
            Duration retryInterval) {

        static final String DEFAULT_EMBEDDING_MODEL = "gemini-embedding-001";
        static final int DEFAULT_DIMENSIONS = 768;
        static final int DEFAULT_MAX_RESULTS = 3;
        static final double DEFAULT_MIN_SCORE = 0.6;
        static final Duration DEFAULT_RETRY_INTERVAL = Duration.ofMinutes(1);

        public Memory {
            if (embeddingModel == null || embeddingModel.isBlank()) {
                embeddingModel = DEFAULT_EMBEDDING_MODEL;
            }
            if (embeddingLocation != null && embeddingLocation.isBlank()) {
                embeddingLocation = null;
            }
            dimensions = positive(dimensions, DEFAULT_DIMENSIONS, "dimensions");
            maxResults = positive(maxResults, DEFAULT_MAX_RESULTS, "max-results");
            if (minScore == null) {
                minScore = DEFAULT_MIN_SCORE;
            } else if (minScore.isNaN() || minScore < 0.0 || minScore > 1.0) {
                throw new IllegalArgumentException("ai.retrieval.memory.min-score 는 0 이상 1 이하여야 한다.");
            }
            if (retryInterval == null) {
                retryInterval = DEFAULT_RETRY_INTERVAL;
            } else if (retryInterval.isZero() || retryInterval.isNegative()) {
                throw new IllegalArgumentException("ai.retrieval.memory.retry-interval 은 0보다 커야 한다.");
            }
        }

        private static int positive(Integer value, int defaultValue, String name) {
            if (value == null) {
                return defaultValue;
            }
            if (value <= 0) {
                throw new IllegalArgumentException("ai.retrieval.memory." + name + " 는 1 이상이어야 한다.");
            }
            return value;
        }
    }
}
