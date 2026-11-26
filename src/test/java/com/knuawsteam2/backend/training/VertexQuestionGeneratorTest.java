package com.knuawsteam2.backend.training;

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

class VertexQuestionGeneratorTest {

    private final VertexAiClient client = mock(VertexAiClient.class);
    private final VertexQuestionGenerator generator = new VertexQuestionGenerator(
            client, new QuizAiProperties(null, null, null, null, null, null), JsonMapper.builder().build());
    private final List<RetrievedChunk> chunks = List.of(new RetrievedChunk("근거 본문입니다.", null, 0.9));
    private final QuestionCounts counts = new QuestionCounts(1, 0, 0);

    @Test
    void 요청에_설정한_모델과_추론_수준과_스키마를_넣는다() {
        when(client.generateContent(any())).thenReturn("{\"questions\":[]}");

        generator.generate("주제", counts, chunks);

        ArgumentCaptor<VertexGenerateRequest> captor = ArgumentCaptor.forClass(VertexGenerateRequest.class);
        verify(client).generateContent(captor.capture());
        VertexGenerateRequest request = captor.getValue();
        assertThat(request.model()).isEqualTo("gemini-4-hydrogen");
        assertThat(request.thinkingLevel()).isEqualTo("low");
        assertThat(request.responseSchema()).isNotNull();
        assertThat(request.maxOutputTokens()).isEqualTo(8192);
        assertThat(request.temperature()).isNull();
        assertThat(generator.name()).isEqualTo("vertex/gemini-4-hydrogen");
    }

    @Test
    void 응답_JSON을_GeneratedQuestion으로_읽는다() {
        when(client.generateContent(any())).thenReturn(
                "{\"questions\":[{\"type\":\"OX\",\"question\":\"q\",\"options\":[\"O\",\"X\"],"
                        + "\"answer\":[\"O\"],\"explanation\":\"e\",\"sourceQuotes\":[\"s\"]}]}");

        List<GeneratedQuestion> result = generator.generate("주제", counts, chunks);

        assertThat(result).containsExactly(new GeneratedQuestion(
                QuestionType.OX, "q", List.of("O", "X"), List.of("O"), "e", List.of("s")));
    }

    @Test
    void 깨진_JSON이나_모르는_유형은_실패_예외다() {
        when(client.generateContent(any())).thenReturn("{");
        assertThatThrownBy(() -> generator.generate("주제", counts, chunks))
                .isInstanceOf(QuestionGenerationFailedException.class)
                .hasNoCause();

        when(client.generateContent(any())).thenReturn("{\"questions\":[{\"type\":\"ESSAY\"}]}");
        assertThatThrownBy(() -> generator.generate("주제", counts, chunks))
                .isInstanceOf(QuestionGenerationFailedException.class)
                .hasNoCause();
    }

    @Test
    void VertexAiException은_실패_예외로_바꾼다() {
        when(client.generateContent(any())).thenThrow(new VertexAiException("boom"));

        assertThatThrownBy(() -> generator.generate("주제", counts, chunks))
                .isInstanceOf(QuestionGenerationFailedException.class);
    }

    @Test
    void 안전_차단_예외도_실패_예외로_바꾼다() {
        when(client.generateContent(any())).thenThrow(new VertexAiSafetyBlockedException("차단 finishReason=SAFETY"));

        assertThatThrownBy(() -> generator.generate("주제", counts, chunks))
                .isInstanceOf(QuestionGenerationFailedException.class);
    }
}
