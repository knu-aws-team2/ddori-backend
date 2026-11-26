package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.ai.VertexAiSafetyBlockedException;
import com.knuawsteam2.backend.global.ai.VertexGenerateRequest;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/** Vertex AI 로 또또의 답 초안을 만든다. 재시도는 공통 클라이언트가 한다. */
public class VertexQaAnswerGenerator implements QaAnswerGenerator {

    private final VertexAiClient client;
    private final QaAiProperties properties;
    private final JsonMapper jsonMapper;

    public VertexQaAnswerGenerator(VertexAiClient client, QaAiProperties properties, JsonMapper jsonMapper) {
        this.client = client;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public QaDraft generate(String question, List<RetrievedChunk> chunks) {
        VertexGenerateRequest request = new VertexGenerateRequest(
                properties.model(),
                properties.thinkingLevel(),
                QaPrompt.systemInstruction(properties),
                QaPrompt.userText(question, chunks),
                QaPrompt.responseSchema(),
                properties.temperature(),
                properties.maxOutputTokens());
        String text;
        try {
            text = client.generateContent(request);
        } catch (VertexAiSafetyBlockedException e) {
            // 차단 사유는 서비스 로그에 남기지 않고, 답 생성이 막혔다는 사실만 알린다.
            throw new QaAnswerBlockedException();
        } catch (VertexAiException e) {
            throw new QaAnswerFailedException(e);
        }
        try {
            Response response = jsonMapper.readValue(text, Response.class);
            if (response == null || response.grounded() == null || response.answer() == null) {
                throw new QaAnswerFailedException();
            }
            List<String> quotes = response.quotes() == null ? List.of() : response.quotes();
            return new QaDraft(response.grounded(), response.answer(), quotes);
        } catch (QaAnswerFailedException e) {
            throw e;
        } catch (RuntimeException e) {
            // 응답 본문에는 질문과 답이 있으므로 cause 로 넘기지 않는다.
            throw new QaAnswerFailedException();
        }
    }

    @Override
    public String name() {
        return "vertex/" + properties.model();
    }

    private record Response(Boolean grounded, String answer, List<String> quotes) {}
}
