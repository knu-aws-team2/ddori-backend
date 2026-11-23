package com.knuawsteam2.backend.alert;

import java.net.http.HttpClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code ai.provider} 값에 따라 쉬운 말 변환기를 고른다. 값이 없으면 외부 호출 변환기를 쓴다.
 */
@Configuration
@EnableConfigurationProperties(GeminiProperties.class)
public class EasyMessageConverterConfig {

    @Bean
    @ConditionalOnProperty(prefix = "ai", name = "provider", havingValue = "gemini", matchIfMissing = true)
    EasyMessageConverter geminiEasyMessageConverter(
            GeminiProperties properties, ObjectProvider<JsonMapper> jsonMapper) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        RestClient.Builder builder = RestClient.builder().requestFactory(requestFactory);
        return new GeminiEasyMessageConverter(
                builder, properties, jsonMapper.getIfAvailable(() -> JsonMapper.builder().build()));
    }

    @Bean
    @ConditionalOnProperty(prefix = "ai", name = "provider", havingValue = "fake")
    EasyMessageConverter fakeEasyMessageConverter() {
        return new FakeEasyMessageConverter();
    }
}
