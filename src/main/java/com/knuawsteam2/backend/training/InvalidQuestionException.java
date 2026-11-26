package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.util.List;
import java.util.Map;

/** 저장하려는 문제 중 검증을 통과하지 못한 문제가 있다. 응답의 rejections에 실패한 문제를 모두 담는다. */
public class InvalidQuestionException extends BusinessException {

    /** index는 요청 questions의 0부터 센 위치다. 문제 내용은 담지 않는다. */
    public record Rejection(int index, QuestionType type, RejectionReason reason) {}

    private final List<Rejection> rejections;

    public InvalidQuestionException(List<Rejection> rejections) {
        super(ErrorCode.INVALID_QUESTION);
        this.rejections = List.copyOf(rejections);
    }

    public List<Rejection> getRejections() {
        return rejections;
    }

    @Override
    public Map<String, Object> getProperties() {
        return Map.of("rejections", rejections);
    }
}
