package com.knuawsteam2.backend.global.ai;

/** Vertex AI가 안전 정책으로 요청이나 응답을 막았을 때 던진다. 메시지에는 차단 사유 이름만 담는다. */
public class VertexAiSafetyBlockedException extends VertexAiException {

    public VertexAiSafetyBlockedException(String message) {
        super(message);
    }
}
