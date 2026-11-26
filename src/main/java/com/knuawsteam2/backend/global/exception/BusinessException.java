package com.knuawsteam2.backend.global.exception;

import java.util.Map;
import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }

    /** 응답 ProblemDetail에 더할 값. 필요한 예외만 덮어쓴다. 비밀번호 같은 입력값은 넣지 않는다. */
    public Map<String, Object> getProperties() {
        return Map.of();
    }
}
