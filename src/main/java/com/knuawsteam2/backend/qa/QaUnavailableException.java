package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class QaUnavailableException extends BusinessException {

    public QaUnavailableException() {
        super(ErrorCode.QA_UNAVAILABLE);
    }
}
