package com.knuawsteam2.backend.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OpenAiCompatibleClientConfigTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(OpenAiCompatibleClientConfig.class);

    @Test
    void 기본값이면_클라이언트_빈이_없다() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN);
        });
    }

    @Test
    void 켜고_주소와_키를_넣으면_클라이언트_빈이_만들어진다() {
        runner.withPropertyValues(
                        "ai.openai-compatible.enabled=true",
                        "ai.openai-compatible.base-url=https://gateway.example/api/v1",
                        "ai.openai-compatible.api-key=test-key")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasBean(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN);
                    assertThat(context.getBean(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN))
                            .isInstanceOf(RestClient.class);
                });
    }

    @Test
    void 요청은_설정한_주소_아래로_Bearer_키를_붙여_보낸다() {
        OpenAiCompatibleProperties properties = new OpenAiCompatibleProperties(
                true, " https://gateway.example/api/v1 ", " test-key ", null, null);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = OpenAiCompatibleClientConfig.configure(builder, properties).build();

        server.expect(requestTo("https://gateway.example/api/v1/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andRespond(withSuccess("{\"id\":\"x\"}", MediaType.APPLICATION_JSON));

        String body = client.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}")
                .retrieve()
                .body(String.class);

        assertThat(body).contains("\"id\"");
        server.verify();
    }

    @Test
    void Spring이_준비한_RestClient_Builder가_있으면_그_설정을_이어받는다() {
        AtomicReference<String> seenAuthorization = new AtomicReference<>();
        AtomicReference<String> seenCustom = new AtomicReference<>();
        RestClient.Builder bootBuilder = RestClient.builder()
                .defaultHeader("X-From-Boot-Builder", "yes")
                .requestInterceptor((request, body, execution) -> {
                    seenAuthorization.set(request.getHeaders().getFirst("Authorization"));
                    seenCustom.set(request.getHeaders().getFirst("X-From-Boot-Builder"));
                    return new MockClientHttpResponse("{}".getBytes(), 200);
                });

        runner.withBean(RestClient.Builder.class, () -> bootBuilder)
                .withPropertyValues(
                        "ai.openai-compatible.enabled=true",
                        "ai.openai-compatible.base-url=https://gateway.example/api/v1",
                        "ai.openai-compatible.api-key=test-key")
                .run(context -> {
                    RestClient client = context.getBean(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN, RestClient.class);
                    client.get().uri("/models").retrieve().toBodilessEntity();

                    assertThat(seenCustom.get()).isEqualTo("yes");
                    assertThat(seenAuthorization.get()).isEqualTo("Bearer test-key");
                });
    }

    @Test
    void 켰는데_주소가_비어_있으면_기동에_실패한다() {
        runner.withPropertyValues("ai.openai-compatible.enabled=true", "ai.openai-compatible.api-key=test-key")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessageContaining("AI_OPENAI_COMPATIBLE_BASE_URL");
                });
    }

    @Test
    void 켰는데_키가_비어_있으면_기동에_실패한다() {
        runner.withPropertyValues(
                        "ai.openai-compatible.enabled=true",
                        "ai.openai-compatible.base-url=https://gateway.example/api/v1",
                        "ai.openai-compatible.api-key= ")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessageContaining("AI_OPENAI_COMPATIBLE_API_KEY");
                });
    }

    @Test
    void 기본_타임아웃이_적용되고_0_이하면_예외가_난다() {
        OpenAiCompatibleProperties defaults = new OpenAiCompatibleProperties(false, null, null, null, null);
        assertThat(defaults.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(defaults.readTimeout()).isEqualTo(Duration.ofSeconds(30));

        assertThatThrownBy(() -> new OpenAiCompatibleProperties(true, null, null, Duration.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OpenAiCompatibleProperties(true, null, null, null, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 문자열로_바꿔도_키가_드러나지_않는다() {
        OpenAiCompatibleProperties properties =
                new OpenAiCompatibleProperties(true, "https://gateway.example/api/v1", "secret-key", null, null);

        assertThat(properties.toString()).doesNotContain("secret-key").contains("[PROTECTED]");
    }

    // .env 처럼 application.yml 의 자리표시자를 채우는 값보다 테스트 설정이 우선한다는 것만 확인한다.
    @Test
    void 테스트_기본_프로퍼티는_application_yml_자리표시자로_켠_스위치보다_우선해_클라이언트를_끈다() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(OpenAiCompatibleClientConfig.class)
                .withPropertyValues(
                        "AI_OPENAI_COMPATIBLE_ENABLED=true",
                        "AI_OPENAI_COMPATIBLE_BASE_URL=https://gateway.example/api/v1",
                        "AI_OPENAI_COMPATIBLE_API_KEY=test-key")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("ai.openai-compatible.enabled", Boolean.class))
                            .isFalse();
                    assertThat(context).doesNotHaveBean(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN);
                });
    }
}
