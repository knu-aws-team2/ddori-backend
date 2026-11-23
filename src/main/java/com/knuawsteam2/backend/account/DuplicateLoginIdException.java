package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class DuplicateLoginIdException extends BusinessException {

    public DuplicateLoginIdException() {
        super(ErrorCode.DUPLICATE_LOGIN_ID);
    }

    public DuplicateLoginIdException(Throwable cause) {
        super(ErrorCode.DUPLICATE_LOGIN_ID, cause);
    }
}
