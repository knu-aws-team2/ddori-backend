package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class QuestionGenerationUnavailableException extends BusinessException {

    public QuestionGenerationUnavailableException() {
        super(ErrorCode.QUESTION_GENERATION_UNAVAILABLE);
    }
}
