package com.knuawsteam2.backend.global.aws;

/**
 * 호출마다 고르는 Guardrail 참조. ID와 버전은 앞뒤 공백을 지우고, 빈 문자열은 값이 없는 것으로 본다.
 * ID가 있으면 버전도 있어야 한다.
 */
public record GuardrailRef(String id, String version) {

    private static final GuardrailRef NONE = new GuardrailRef(null, null);

    public GuardrailRef {
        id = blankToNull(id);
        version = blankToNull(version);
        if (id != null && version == null) {
            throw new IllegalArgumentException("Guardrail ID가 있으면 버전도 필요하다.");
        }
    }

    public static GuardrailRef none() {
        return NONE;
    }

    public boolean configured() {
        return id != null;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
