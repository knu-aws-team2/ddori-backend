package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

/**
 * 없는 코드, 만료된 코드, 이미 쓴 코드 모두 이 예외로 응답한다.
 * 이유를 나눠 알려 주면 어떤 코드가 실제로 있는지 드러나기 때문이다.
 */
public class InvalidLinkCodeException extends BusinessException {

    public InvalidLinkCodeException() {
        super(ErrorCode.INVALID_LINK_CODE);
    }
}
