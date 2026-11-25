package com.knuawsteam2.backend.global.ai;

/** Vertex AI 호출이나 응답 해석이 실패했을 때 던진다. */
public class VertexAiException extends RuntimeException {

    private final Integer statusCode;

    public VertexAiException(String message) {
        this(message, null, null);
    }

    public VertexAiException(String message, Throwable cause) {
        this(message, cause, null);
    }

    public VertexAiException(String message, Throwable cause, Integer statusCode) {
        super(message, cause);
        this.statusCode = statusCode;
    }

    /** HTTP 상태 코드. HTTP 응답과 무관한 실패면 null. */
    public Integer statusCode() {
        return statusCode;
    }
}
