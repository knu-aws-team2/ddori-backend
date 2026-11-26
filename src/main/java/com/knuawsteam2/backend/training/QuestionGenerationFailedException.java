package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class QuestionGenerationFailedException extends BusinessException {

    public QuestionGenerationFailedException() {
        super(ErrorCode.QUESTION_GENERATION_FAILED);
    }

    public QuestionGenerationFailedException(Throwable cause) {
        super(ErrorCode.QUESTION_GENERATION_FAILED, cause);
    }
}
