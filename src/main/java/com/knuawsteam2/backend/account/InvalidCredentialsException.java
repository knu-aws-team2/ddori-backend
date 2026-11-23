package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

/**
 * 아이디가 없을 때와 비밀번호가 틀렸을 때 모두 던진다.
 * 둘을 구분해 알려 주면 어떤 아이디가 가입돼 있는지 드러나기 때문이다.
 */
public class InvalidCredentialsException extends BusinessException {

    public InvalidCredentialsException() {
        super(ErrorCode.INVALID_CREDENTIALS);
    }
}
