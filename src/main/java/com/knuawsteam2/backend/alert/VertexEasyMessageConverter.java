package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.ai.VertexAiClient;
import com.knuawsteam2.backend.global.ai.VertexAiException;
import com.knuawsteam2.backend.global.ai.VertexGenerateRequest;
import tools.jackson.databind.json.JsonMapper;

/** Vertex AI 로 재난문자를 쉬운 말로 바꾸는 변환기. 재시도는 공통 클라이언트가 한다. */
public class VertexEasyMessageConverter implements EasyMessageConverter {

    private final VertexAiClient client;
    private final EasyMessageAiProperties properties;
    private final JsonMapper jsonMapper;

    public VertexEasyMessageConverter(
            VertexAiClient client, EasyMessageAiProperties properties, JsonMapper jsonMapper) {
        this.client = client;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public EasyMessage convert(DisasterMessage message) {
        VertexGenerateRequest request = new VertexGenerateRequest(
                properties.model(),
                properties.thinkingLevel(),
                EasyMessagePrompt.systemInstruction(),
                EasyMessagePrompt.userText(message),
                EasyMessagePrompt.responseSchema(),
                properties.temperature(),
                properties.maxOutputTokens());
        String text;
        try {
            text = client.generateContent(request);
        } catch (VertexAiException e) {
            throw new EasyMessageConversionException("쉬운 말 변환 호출에 실패했다. " + e.getMessage(), e);
        }
        try {
            EasyMessage result = jsonMapper.readValue(text, EasyMessage.class);
            if (result == null) {
                throw new EasyMessageConversionException("쉬운 말 변환 결과가 비어 있다.");
            }
            return result;
        } catch (EasyMessageConversionException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new EasyMessageConversionException("쉬운 말 변환 결과가 JSON 형식이 아니다.", e);
        }
    }

    @Override
    public String name() {
        return "vertex/" + properties.model();
    }
}
