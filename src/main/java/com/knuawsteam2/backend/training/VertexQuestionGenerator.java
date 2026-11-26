package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.ai.VertexGenerateRequest;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/** Vertex AI 로 훈련 문제 후보를 만든다. 재시도는 공통 클라이언트가 한다. */
public class VertexQuestionGenerator implements QuestionGenerator {

    private final VertexAiClient client;
    private final QuizAiProperties properties;
    private final JsonMapper jsonMapper;

    public VertexQuestionGenerator(VertexAiClient client, QuizAiProperties properties, JsonMapper jsonMapper) {
        this.client = client;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public List<GeneratedQuestion> generate(String topic, QuestionCounts counts, List<RetrievedChunk> chunks) {
        VertexGenerateRequest request = new VertexGenerateRequest(
                properties.model(),
                properties.thinkingLevel(),
                QuestionGenerationPrompt.SYSTEM_INSTRUCTION,
                QuestionGenerationPrompt.userText(topic, counts, chunks),
                QuestionGenerationPrompt.responseSchema(),
                properties.temperature(),
                properties.maxOutputTokens());
        String text;
        try {
            text = client.generateContent(request);
        } catch (VertexAiException e) {
            throw new QuestionGenerationFailedException(e);
        }
        try {
            Response response = jsonMapper.readValue(text, Response.class);
            if (response == null || response.questions() == null) {
                throw new QuestionGenerationFailedException();
            }
            return response.questions();
        } catch (QuestionGenerationFailedException e) {
            throw e;
        } catch (RuntimeException e) {
            // 응답 본문에는 문제 내용이 있으므로 cause 로 넘기지 않는다.
            throw new QuestionGenerationFailedException();
        }
    }

    @Override
    public String name() {
        return "vertex/" + properties.model();
    }

    private record Response(List<GeneratedQuestion> questions) {}
}
