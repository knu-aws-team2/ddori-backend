package com.knuawsteam2.backend.global.ai;

import java.util.Map;

/** 기능이 만드는 generateContent 요청. model과 userText만 필수이고 나머지는 null이면 본문에서 뺀다. */
public record VertexGenerateRequest(
        String model,
        String thinkingLevel,
        String systemInstruction,
        String userText,
        Map<String, Object> responseSchema,
        Double temperature,
        Integer maxOutputTokens) {

    public VertexGenerateRequest {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("model은 비어 있을 수 없다.");
        }
        if (userText == null || userText.isBlank()) {
            throw new IllegalArgumentException("userText는 비어 있을 수 없다.");
        }
    }
}
