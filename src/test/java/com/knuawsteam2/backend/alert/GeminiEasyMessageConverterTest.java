package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class GeminiEasyMessageConverterTest {

    private static final String URL = "http://gemini.test/v1beta/models/test-model:generateContent";
    private static final String GOOD_JSON =
            "{\"sentence\":\"땅이 흔들려요.\",\"terms\":[{\"word\":\"낙하물\",\"meaning\":\"위에서 떨어지는 물건\"}]}";

    private final DisasterMessage message = new DisasterMessage(
            "1", "낙하물에 주의하세요.", "대구광역시 북구", "긴급재난", "지진", Instant.parse("2026-11-23T01:00:00Z"));

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private GeminiEasyMessageConverter converter;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        converter = converterWithKey("test-key");
    }

    private GeminiEasyMessageConverter converterWithKey(String key) {
        var props = new GeminiProperties(key, "test-model", "http://gemini.test",
                Duration.ofSeconds(3), Duration.ofSeconds(10), Duration.ZERO);
        return new GeminiEasyMessageConverter(builder, props, JsonMapper.builder().build());
    }

    private static String body(String text, String finishReason) {
        return body(text, finishReason, "");
    }

    private static String body(String text, String finishReason, String extraPart) {
        String escaped = text.replace("\\", "\\\\").replace("\"", "\\\"");
        return "{\"candidates\":[{\"content\":{\"parts\":[" + extraPart + "{\"text\":\"" + escaped
                + "\"}]},\"finishReason\":\"" + finishReason + "\"}]}";
    }

    @Test
    void 정상_응답을_쉬운_말로_바꾼다() {
        server.expect(requestTo(URL))
                .andExpect(method(POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(containsString("대구광역시 북구")))
                .andExpect(jsonPath("$.systemInstruction").exists())
                .andExpect(jsonPath("$.generationConfig.responseSchema.required").value(hasItems("sentence", "terms")))
                .andExpect(jsonPath("$.generationConfig.temperature").value(0.2))
                .andExpect(jsonPath("$.generationConfig.maxOutputTokens").value(1024))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig").doesNotExist())
                .andRespond(withSuccess(body(GOOD_JSON, "STOP"), MediaType.APPLICATION_JSON));

        EasyMessage result = converter.convert(message);

        assertThat(result.sentence()).isEqualTo("땅이 흔들려요.");
        assertThat(result.terms()).hasSize(1);
        assertThat(result.terms().get(0).word()).isEqualTo("낙하물");
        server.verify();
    }

    @Test
    void 생각_파트는_건너뛰고_본문을_읽는다() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess(body(GOOD_JSON, "STOP", "{\"thought\":true,\"text\":\"생각\"},"),
                        MediaType.APPLICATION_JSON));

        assertThat(converter.convert(message).sentence()).isEqualTo("땅이 흔들려요.");
    }

    @Test
    void 서버_오류면_한_번_다시_시도한다() {
        server.expect(once(), requestTo(URL)).andRespond(withServerError());
        server.expect(once(), requestTo(URL))
                .andRespond(withSuccess(body(GOOD_JSON, "STOP"), MediaType.APPLICATION_JSON));

        assertThat(converter.convert(message).sentence()).isEqualTo("땅이 흔들려요.");
        server.verify();
    }

    @Test
    void 요청이_많다는_429도_한_번_다시_시도한다() {
        server.expect(once(), requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(once(), requestTo(URL))
                .andRespond(withSuccess(body(GOOD_JSON, "STOP"), MediaType.APPLICATION_JSON));

        assertThat(converter.convert(message).sentence()).isEqualTo("땅이 흔들려요.");
        server.verify();
    }

    @Test
    void 두_번_모두_서버_오류면_예외를_던진다() {
        server.expect(once(), requestTo(URL)).andRespond(withServerError());
        server.expect(once(), requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class);
        server.verify();
    }

    @Test
    void 잘못된_요청_400은_다시_시도하지_않는다() {
        server.expect(once(), requestTo(URL)).andRespond(withBadRequest());

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class)
                .hasMessageNotContaining("test-key");
        server.verify();
    }

    @Test
    void 길이_때문에_끊긴_응답은_실패로_본다() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess(body(GOOD_JSON, "MAX_TOKENS"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class);
    }

    @Test
    void 차단된_응답은_실패로_본다() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class);
    }

    @Test
    void JSON이_아닌_본문은_실패로_본다() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess(body("JSON 아님", "STOP"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class);
    }

    @Test
    void 키가_비어_있으면_요청_없이_예외를_던진다() {
        for (String key : new String[] {null, "", "  "}) {
            GeminiEasyMessageConverter noKey = converterWithKey(key);

            assertThatThrownBy(() -> noKey.convert(message))
                    .isInstanceOf(EasyMessageConversionException.class);
        }
        server.verify();
    }

    @Test
    void 모델이_비어_있으면_기본_모델로_요청한다() {
        var props = new GeminiProperties("test-key", "  ", "http://gemini.test",
                Duration.ofSeconds(3), Duration.ofSeconds(10), Duration.ZERO);
        var blankModel = new GeminiEasyMessageConverter(builder, props, JsonMapper.builder().build());
        server.expect(requestTo("http://gemini.test/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withSuccess(body(GOOD_JSON, "STOP"), MediaType.APPLICATION_JSON));

        assertThat(blankModel.name()).isEqualTo("gemini/gemini-2.5-flash");
        assertThat(blankModel.convert(message).sentence()).isEqualTo("땅이 흔들려요.");
        server.verify();
    }

    @Test
    void 이름에_모델이_들어_있다() {
        assertThat(converter.name()).isEqualTo("gemini/test-model");
    }
}
