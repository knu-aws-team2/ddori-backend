package com.knuawsteam2.backend.global.aws;

import java.util.List;

/**
 * Guardrail 검사 결과. {@code reasons}에는 막은 정책 이름만 담는다. 문장이나 점수는 담지 않는다.
 */
public record GuardrailResult(boolean blocked, List<String> reasons) {

    public GuardrailResult {
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
    }
}
