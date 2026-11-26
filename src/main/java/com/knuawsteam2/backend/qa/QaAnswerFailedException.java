package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class QaAnswerFailedException extends BusinessException {

    public QaAnswerFailedException() {
        super(ErrorCode.QA_ANSWER_FAILED);
    }

    public QaAnswerFailedException(Throwable cause) {
        super(ErrorCode.QA_ANSWER_FAILED, cause);
    }
}
