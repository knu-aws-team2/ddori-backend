package com.knuawsteam2.backend.global.ai;

import java.net.http.HttpClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** {@code ai.provider}가 {@code vertex}(기본)일 때 Vertex AI 공통 클라이언트를 등록한다. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "ai", name = "provider", havingValue = "vertex", matchIfMissing = true)
@EnableConfigurationProperties(VertexAiProperties.class)
public class VertexAiConfig {

    @Bean
    VertexAccessTokenProvider vertexAccessTokenProvider(VertexAiProperties properties) {
        return new GoogleCredentialsTokenProvider(properties.credentialsBase64());
    }

    @Bean
    VertexAiClient vertexAiClient(
            VertexAiProperties properties,
            VertexAccessTokenProvider tokenProvider,
            ObjectProvider<RestClient.Builder> builderProvider,
            ObjectProvider<JsonMapper> jsonMapperProvider) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        RestClient restClient = builderProvider.getIfAvailable(RestClient::builder)
                .requestFactory(requestFactory)
                .baseUrl(properties.baseUrl())
                .build();
        JsonMapper jsonMapper = jsonMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
        return new VertexAiClient(restClient, properties, tokenProvider, jsonMapper);
    }
}
