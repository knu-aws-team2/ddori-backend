package com.knuawsteam2.backend.global.aws;

/**
 * Guardrail 검사를 하지 못했을 때 던진다. 메시지에 검사한 문장을 넣지 않는다.
 */
public class GuardrailCheckException extends RuntimeException {

    public GuardrailCheckException(String message, Throwable cause) {
        super(message, cause);
    }
}
