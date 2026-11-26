package com.knuawsteam2.backend.qa;

/** 답을 만드는 모델이 안전 정책으로 응답을 거부했다. 질문과 답은 담지 않는다. */
public class QaAnswerBlockedException extends RuntimeException {

    public QaAnswerBlockedException() {
        super("답 생성이 안전 정책으로 차단되었다.");
    }
}
