package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/** {@code ai.provider} 값에 따라 문제 생성기를 고른다. 값이 없으면 Vertex AI, {@code fake} 는 가짜 생성기다. */
@Configuration
@EnableConfigurationProperties(QuizAiProperties.class)
public class QuestionGeneratorConfig {

    @Bean
    @ConditionalOnProperty(prefix = "ai", name = "provider", havingValue = "vertex", matchIfMissing = true)
    QuestionGenerator vertexQuestionGenerator(
            VertexAiClient client, QuizAiProperties properties, ObjectProvider<JsonMapper> jsonMapper) {
        return new VertexQuestionGenerator(
                client, properties, jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()));
    }

    @Bean
    @ConditionalOnProperty(prefix = "ai", name = "provider", havingValue = "fake")
    QuestionGenerator fakeQuestionGenerator() {
        return new FakeQuestionGenerator();
    }
}
