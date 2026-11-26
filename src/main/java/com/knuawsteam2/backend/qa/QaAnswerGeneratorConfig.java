package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code ai.provider} 값에 따라 답변 생성기를 고른다. 값이 없으면 Vertex AI, {@code fake} 는 가짜 생성기다.
 * 설정 바인딩은 {@link QaConfig} 가 한 번만 등록한다.
 */
@Configuration
public class QaAnswerGeneratorConfig {

    @Bean
    @ConditionalOnProperty(prefix = "ai", name = "provider", havingValue = "vertex", matchIfMissing = true)
    QaAnswerGenerator vertexQaAnswerGenerator(
            VertexAiClient client, QaAiProperties properties, ObjectProvider<JsonMapper> jsonMapper) {
        return new VertexQaAnswerGenerator(
                client, properties, jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()));
    }

    @Bean
    @ConditionalOnProperty(prefix = "ai", name = "provider", havingValue = "fake")
    QaAnswerGenerator fakeQaAnswerGenerator(QaAiProperties properties) {
        return new FakeQaAnswerGenerator(properties);
    }
}
