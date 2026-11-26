package com.knuawsteam2.backend.qa;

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
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class VertexQaAnswerGeneratorTest {

    private final VertexAiClient client = mock(VertexAiClient.class);
    private static final QaAiProperties PROPERTIES =
            new QaAiProperties(null, null, null, null, null, null, null, null, null);
    private final VertexQaAnswerGenerator generator =
            new VertexQaAnswerGenerator(client, PROPERTIES, JsonMapper.builder().build());
    private final List<RetrievedChunk> chunks = List.of(new RetrievedChunk("근거 글", "a", 0.9));

    @Test
    void 설정의_모델과_생성_옵션을_요청에_넣는다() {
        when(client.generateContent(any())).thenReturn("{\"grounded\":true,\"answer\":\"a\",\"quotes\":[\"q\"]}");

        generator.generate("질문", chunks);

        ArgumentCaptor<VertexGenerateRequest> captor = ArgumentCaptor.forClass(VertexGenerateRequest.class);
        verify(client).generateContent(captor.capture());
        VertexGenerateRequest request = captor.getValue();
        assertThat(request.model()).isEqualTo("gemini-3.5-flash-lite");
        assertThat(request.thinkingLevel()).isEqualTo("minimal");
        assertThat(request.temperature()).isEqualTo(0.2);
        assertThat(request.maxOutputTokens()).isEqualTo(1024);
        assertThat(request.systemInstruction()).isEqualTo(QaPrompt.systemInstruction(PROPERTIES));
        assertThat(request.userText()).isEqualTo(QaPrompt.userText("질문", chunks));
    }

    @Test
    void 응답_JSON을_초안으로_읽는다() {
        when(client.generateContent(any())).thenReturn("{\"grounded\":true,\"answer\":\"a\",\"quotes\":[\"q\"]}");

        QaDraft draft = generator.generate("질문", chunks);

        assertThat(draft).isEqualTo(new QaDraft(true, "a", List.of("q")));
    }

    @Test
    void 인용이_null이면_빈_목록이다() {
        when(client.generateContent(any())).thenReturn("{\"grounded\":false,\"answer\":\"a\",\"quotes\":null}");

        assertThat(generator.generate("질문", chunks).quotes()).isEmpty();
    }

    @Test
    void 깨진_JSON은_원인과_본문_없이_실패한다() {
        when(client.generateContent(any())).thenReturn("비밀 응답 본문 {깨짐");

        assertThatThrownBy(() -> generator.generate("질문", chunks))
                .isInstanceOf(QaAnswerFailedException.class)
                .hasNoCause()
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain("비밀 응답 본문"));
    }

    @Test
    void 필드가_빠지면_실패한다() {
        when(client.generateContent(any())).thenReturn("{\"grounded\":true}");

        assertThatThrownBy(() -> generator.generate("질문", chunks)).isInstanceOf(QaAnswerFailedException.class);
    }

    @Test
    void Vertex_오류는_원인을_유지한채_바뀐다() {
        VertexAiException cause = new VertexAiException("실패");
        when(client.generateContent(any())).thenThrow(cause);

        assertThatThrownBy(() -> generator.generate("질문", chunks))
                .isInstanceOf(QaAnswerFailedException.class)
                .hasCause(cause);
    }

    @Test
    void 안전_차단은_차단_예외로_바뀐다() {
        VertexAiSafetyBlockedException cause = new VertexAiSafetyBlockedException("차단 finishReason=SAFETY");
        when(client.generateContent(any())).thenThrow(cause);

        assertThatThrownBy(() -> generator.generate("질문", chunks))
                .isInstanceOf(QaAnswerBlockedException.class)
                .hasNoCause();
    }
}
