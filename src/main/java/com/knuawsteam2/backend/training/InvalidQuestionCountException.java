package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class InvalidQuestionCountException extends BusinessException {

    public InvalidQuestionCountException() {
        super(ErrorCode.INVALID_INPUT);
    }
}
