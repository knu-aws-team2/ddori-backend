package com.knuawsteam2.backend.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class VertexAiClientTest {

    private static final String URL = "https://aiplatform.googleapis.com/v1/projects/p/locations/global"
            + "/publishers/google/models/m:generateContent";

    private static class FakeTokenProvider implements VertexAccessTokenProvider {
        final AtomicInteger invalidations = new AtomicInteger();

        @Override
        public String accessToken() {
            return invalidations.get() == 0 ? "t1" : "t2";
        }

        @Override
        public void invalidate() {
            invalidations.incrementAndGet();
        }
    }

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private FakeTokenProvider tokens;
    private VertexAiClient client;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder().baseUrl("https://aiplatform.googleapis.com");
        server = MockRestServiceServer.bindTo(builder).build();
        tokens = new FakeTokenProvider();
        client = clientWithProject("p");
    }

    private VertexAiClient clientWithProject(String projectId) {
        VertexAiProperties props =
                new VertexAiProperties(projectId, null, null, null, null, null, Duration.ZERO);
        return new VertexAiClient(builder.build(), props, tokens, JsonMapper.builder().build());
    }

    private static VertexGenerateRequest fullRequest() {
        return new VertexGenerateRequest("m", "minimal", "시스템", "사용자 글",
                Map.of("type", "OBJECT"), 0.2, 2048);
    }

    private static VertexGenerateRequest minimalRequest() {
        return new VertexGenerateRequest("m", null, null, "사용자 글", null, null, null);
    }

    private static String ok(String text) {
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"" + text
                + "\"}]},\"finishReason\":\"STOP\"}]}";
    }

    private void expectOk() {
        server.expect(requestTo(URL)).andRespond(withSuccess(ok("답"), MediaType.APPLICATION_JSON));
    }

    @Test
    void 요청_주소와_헤더와_본문을_맞게_만든다() {
        server.expect(requestTo(URL))
                .andExpect(method(POST))
                .andExpect(header("Authorization", "Bearer t1"))
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("사용자 글"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("시스템"))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig.thinkingLevel").value("minimal"))
                .andExpect(jsonPath("$.generationConfig.maxOutputTokens").value(2048))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseSchema.type").value("OBJECT"))
                .andRespond(withSuccess(ok("답"), MediaType.APPLICATION_JSON));

        assertThat(client.generateContent(fullRequest())).isEqualTo("답");
        server.verify();
    }

    @Test
    void 값이_없는_선택_항목은_본문에서_뺀다() {
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.systemInstruction").doesNotExist())
                .andExpect(jsonPath("$.generationConfig.thinkingConfig").doesNotExist())
                .andExpect(jsonPath("$.generationConfig.responseSchema").doesNotExist())
                .andExpect(jsonPath("$.generationConfig.responseMimeType").doesNotExist())
                .andExpect(jsonPath("$.generationConfig.temperature").doesNotExist())
                .andExpect(jsonPath("$.generationConfig.maxOutputTokens").doesNotExist())
                .andRespond(withSuccess(ok("답"), MediaType.APPLICATION_JSON));

        client.generateContent(minimalRequest());
        server.verify();
    }

    @Test
    void thought_파트는_건너뛰고_본문을_돌려준다() {
        String body = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"생각\",\"thought\":true},"
                + "{\"text\":\"본문\"}]},\"finishReason\":\"STOP\"}]}";
        server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThat(client.generateContent(minimalRequest())).isEqualTo("본문");
    }

    @Test
    void 서버_오류_뒤_성공하면_두_번_호출한다() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        expectOk();

        assertThat(client.generateContent(minimalRequest())).isEqualTo("답");
        server.verify();
    }

    @Test
    void 요청_과다가_두_번이면_실패한다() {
        server.expect(times(2), requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiException.class)
                .hasMessageContaining("status=429");
        server.verify();
    }

    @Test
    void 서버_오류가_두_번이면_상태_코드와_함께_실패한다() {
        server.expect(times(2), requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiException.class)
                .hasMessageContaining("status=503");
        server.verify();
    }

    @Test
    void 연결_오류_뒤_성공하면_다시_부른다() {
        server.expect(requestTo(URL)).andRespond(request -> {
            throw new java.net.SocketTimeoutException("timeout");
        });
        expectOk();

        assertThat(client.generateContent(minimalRequest())).isEqualTo("답");
        server.verify();
    }

    @Test
    void 인증_실패가_두_번이면_토큰을_한_번_버리고_실패한다() {
        server.expect(times(2), requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiException.class)
                .hasMessageContaining("status=401");
        assertThat(tokens.invalidations.get()).isEqualTo(1);
        server.verify();
    }

    @Test
    void 인증_실패이면_토큰을_버리고_새_토큰으로_다시_부른다() {
        server.expect(requestTo(URL))
                .andExpect(header("Authorization", "Bearer t1"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo(URL))
                .andExpect(header("Authorization", "Bearer t2"))
                .andRespond(withSuccess(ok("답"), MediaType.APPLICATION_JSON));

        assertThat(client.generateContent(minimalRequest())).isEqualTo("답");
        assertThat(tokens.invalidations.get()).isEqualTo(1);
        server.verify();
    }

    @Test
    void 그_밖의_4xx는_한_번만_부르고_실패한다() {
        for (HttpStatus status : new HttpStatus[] {HttpStatus.BAD_REQUEST, HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND}) {
            server.reset();
            server.expect(requestTo(URL)).andRespond(withStatus(status));

            assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                    .isInstanceOf(VertexAiException.class)
                    .hasMessageContaining("status=" + status.value())
                    .hasNoCause();
            server.verify();
        }
    }

    @Test
    void 차단된_요청은_실패한다() {
        server.expect(requestTo(URL)).andRespond(
                withSuccess("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiException.class)
                .hasMessageContaining("reason=SAFETY");
    }

    @Test
    void 후보가_없으면_실패한다() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generateContent(minimalRequest())).isInstanceOf(VertexAiException.class);
    }

    @Test
    void 정상_종료가_아니면_실패한다() {
        String body = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"잘림\"}]},\"finishReason\":\"MAX_TOKENS\"}]}";
        server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiException.class)
                .hasMessageContaining("finishReason=MAX_TOKENS");
    }

    @Test
    void 안전_사유로_끝나면_안전_차단_예외다() {
        for (String reason : new String[] {"SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII"}) {
            server.reset();
            String body = "{\"candidates\":[{\"finishReason\":\"" + reason + "\"}]}";
            server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

            assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                    .isInstanceOf(VertexAiSafetyBlockedException.class)
                    .hasMessageContaining("finishReason=" + reason);
        }
    }

    @Test
    void 요청이_차단되면_안전_차단_예외다() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"promptFeedback\":{\"blockReason\":\"PROHIBITED_CONTENT\"}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiSafetyBlockedException.class)
                .hasMessageContaining("reason=PROHIBITED_CONTENT");
    }

    @Test
    void MAX_TOKENS는_안전_차단이_아닌_일반_실패다() {
        String body = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"잘림\"}]},\"finishReason\":\"MAX_TOKENS\"}]}";
        server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiException.class)
                .isNotInstanceOf(VertexAiSafetyBlockedException.class);
    }

    @Test
    void 본문_파트가_없으면_실패한다() {
        String body = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"생각\",\"thought\":true}]},"
                + "\"finishReason\":\"STOP\"}]}";
        server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generateContent(minimalRequest())).isInstanceOf(VertexAiException.class);
    }

    @Test
    void 모델이나_사용자_글이_비면_요청을_만들_수_없다() {
        assertThatThrownBy(() -> new VertexGenerateRequest(" ", null, null, "글", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new VertexGenerateRequest("m", null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generateContent는_지역_설정이어도_baseUrl_호스트로_보낸다() {
        VertexAiProperties props = new VertexAiProperties("p", "us-central1", null, null, null, null, Duration.ZERO);
        VertexAiClient regional = new VertexAiClient(builder.build(), props, tokens, JsonMapper.builder().build());
        server.expect(requestTo("https://aiplatform.googleapis.com/v1/projects/p/locations/us-central1"
                        + "/publishers/google/models/m:generateContent"))
                .andRespond(withSuccess(ok("답"), MediaType.APPLICATION_JSON));

        assertThat(regional.generateContent(minimalRequest())).isEqualTo("답");
        server.verify();
    }

    @Test
    void 프로젝트_ID가_비면_호출_없이_실패한다() {
        VertexAiClient noProject = clientWithProject(" ");

        assertThatThrownBy(() -> noProject.generateContent(minimalRequest()))
                .isInstanceOf(VertexAiException.class)
                .hasMessageContaining("AI_VERTEX_PROJECT_ID");
        server.verify();
    }
}
