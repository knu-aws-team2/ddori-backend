package com.knuawsteam2.backend.global.retrieval;

import java.util.Locale;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 근거 검색 구현 선택. {@code provider}를 비우면 null로 두고, 고르는 쪽이 정한다. */
@ConfigurationProperties("ai.retrieval")
public record RetrievalProperties(String provider) {

    private static final Set<String> PROVIDERS = Set.of("bedrock", "fake");

    public RetrievalProperties {
        if (provider == null || provider.isBlank()) {
            provider = null;
        } else {
            provider = provider.strip().toLowerCase(Locale.ROOT);
            if ("memory".equals(provider)) {
                throw new IllegalArgumentException(
                        "ai.retrieval.provider=memory 검색기는 지웠다. bedrock 이나 fake 를 쓴다.");
            }
            if (!PROVIDERS.contains(provider)) {
                throw new IllegalArgumentException("ai.retrieval.provider 는 bedrock, fake 중 하나여야 한다.");
            }
        }
    }
}
