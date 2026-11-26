package com.knuawsteam2.backend.global.retrieval;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * Bedrock 스위치는 켰는데 검색기 종류를 정하지 않으면 조용히 fake 로 떨어진다.
 * 서버가 뜰 때 한 번 경고해 알아챌 수 있게 한다.
 */
@Configuration(proxyBeanMethods = false)
class RetrievalFallbackWarning {

    private static final Logger log = LoggerFactory.getLogger(RetrievalFallbackWarning.class);

    RetrievalFallbackWarning(
            @Value("${aws.bedrock.enabled:false}") boolean bedrockEnabled,
            @Value("${ai.retrieval.provider:fake}") String provider) {
        if (bedrockEnabled && provider != null && (provider.isBlank() || "fake".equalsIgnoreCase(provider.trim()))) {
            log.warn("AWS_BEDROCK_ENABLED=true인데 AI_RETRIEVAL_PROVIDER가 fake라 Knowledge Base 대신 고정 근거를 쓴다. "
                    + "Bedrock 검색을 쓰려면 AI_RETRIEVAL_PROVIDER=bedrock을 넣는다.");
        }
    }
}
