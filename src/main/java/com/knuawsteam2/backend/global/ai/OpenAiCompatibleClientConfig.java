package com.knuawsteam2.backend.global.ai;

import java.net.http.HttpClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * {@code ai.openai-compatible.enabled=true}일 때만 OpenAI 호환 API를 부르는 {@link RestClient}를 등록한다.
 * 주소와 키만 정해 두고, 요청 본문(모델 ID, 추론 수준, 응답 형식)은 쓰는 기능이 만든다.
 * 쓰는 쪽은 {@code @Qualifier(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN)}으로 주입받는다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "ai.openai-compatible", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(OpenAiCompatibleProperties.class)
public class OpenAiCompatibleClientConfig {

    public static final String REST_CLIENT_BEAN = "openAiCompatibleRestClient";

    @Bean(REST_CLIENT_BEAN)
    RestClient openAiCompatibleRestClient(
            OpenAiCompatibleProperties properties, ObjectProvider<RestClient.Builder> builderProvider) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        // Spring Boot 가 준비한 빌더(앱 JSON 설정, HTTP 호출 지표)를 이어받는다. 주입할 때마다 새 복사본이다.
        RestClient.Builder builder = builderProvider.getIfAvailable(RestClient::builder);
        return configure(builder.requestFactory(requestFactory), properties).build();
    }

    static RestClient.Builder configure(RestClient.Builder builder, OpenAiCompatibleProperties properties) {
        String baseUrl = requireText(properties.baseUrl(), "base-url", "AI_OPENAI_COMPATIBLE_BASE_URL");
        String apiKey = requireText(properties.apiKey(), "api-key", "AI_OPENAI_COMPATIBLE_API_KEY");
        return builder.baseUrl(baseUrl).defaultHeaders(headers -> headers.setBearerAuth(apiKey));
    }

    private static String requireText(String value, String key, String envVar) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "ai.openai-compatible.enabled=true이면 ai.openai-compatible." + key + "(" + envVar + ")가 필요하다.");
        }
        return value.trim();
    }
}
