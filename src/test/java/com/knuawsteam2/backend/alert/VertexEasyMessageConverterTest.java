package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.ai.VertexAiSafetyBlockedException;
import com.knuawsteam2.backend.global.ai.VertexGenerateRequest;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class VertexEasyMessageConverterTest {

    private final VertexAiClient client = mock(VertexAiClient.class);
    private final VertexEasyMessageConverter converter = new VertexEasyMessageConverter(
            client, new EasyMessageAiProperties(null, null, null, null), JsonMapper.builder().build());

    private final DisasterMessage message = new DisasterMessage(
            "1", "규모 5.0 지진이 발생했습니다.", "경북", "긴급재난", "지진", Instant.parse("2026-01-01T00:00:00Z"));

    @Test
    @SuppressWarnings("unchecked")
    void 속성과_프롬프트로_요청을_만든다() {
        when(client.generateContent(any())).thenReturn("{\"sentence\":\"땅이 흔들려요.\",\"terms\":[]}");

        converter.convert(message);

        ArgumentCaptor<VertexGenerateRequest> captor = ArgumentCaptor.forClass(VertexGenerateRequest.class);
        verify(client).generateContent(captor.capture());
        VertexGenerateRequest request = captor.getValue();
        assertThat(request.model()).isEqualTo("gemini-3.5-flash-lite");
        assertThat(request.thinkingLevel()).isEqualTo("minimal");
        assertThat(request.maxOutputTokens()).isEqualTo(2048);
        assertThat(request.temperature()).isEqualTo(0.2);
        assertThat(request.systemInstruction()).isEqualTo(EasyMessagePrompt.systemInstruction());
        assertThat(request.userText()).isEqualTo(EasyMessagePrompt.userText(message));
        assertThat(request.responseSchema().get("required")).isEqualTo(List.of("sentence", "terms"));
    }

    @Test
    void 결과_JSON을_쉬운_말로_읽는다() {
        when(client.generateContent(any())).thenReturn(
                "{\"sentence\":\"땅이 흔들려요.\",\"terms\":[{\"word\":\"규모\",\"meaning\":\"흔들림의 크기\"}]}");

        EasyMessage result = converter.convert(message);

        assertThat(result.sentence()).isEqualTo("땅이 흔들려요.");
        assertThat(result.terms()).containsExactly(new Term("규모", "흔들림의 크기"));
    }

    @Test
    void JSON이_아니면_변환_예외다() {
        when(client.generateContent(any())).thenReturn("그냥 글");

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class)
                .hasMessage("쉬운 말 변환 결과가 JSON 형식이 아니다.");
    }

    @Test
    void null_문자열이면_변환_예외다() {
        when(client.generateContent(any())).thenReturn("null");

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class)
                .hasMessage("쉬운 말 변환 결과가 비어 있다.");
    }

    @Test
    void 클라이언트_실패는_변환_예외로_감싼다() {
        VertexAiException failure = new VertexAiException("Vertex AI 호출에 실패했다. status=500");
        when(client.generateContent(any())).thenThrow(failure);

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class)
                .hasMessageContaining("쉬운 말 변환 호출에 실패했다.")
                .hasCause(failure);
    }

    @Test
    void 이름은_vertex와_모델이다() {
        assertThat(converter.name()).isEqualTo("vertex/gemini-3.5-flash-lite");
    }

    @Test
    void 안전_차단_예외도_변환_예외로_감싼다() {
        VertexAiSafetyBlockedException failure = new VertexAiSafetyBlockedException("차단 finishReason=SAFETY");
        when(client.generateContent(any())).thenThrow(failure);

        assertThatThrownBy(() -> converter.convert(message))
                .isInstanceOf(EasyMessageConversionException.class)
                .hasMessageContaining("쉬운 말 변환 호출에 실패했다.")
                .hasCause(failure);
    }
}
