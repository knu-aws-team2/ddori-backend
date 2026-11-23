package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

/**
 * 없는 아이와 다른 보호자의 아이 모두 이 예외로 응답한다.
 * 403으로 나눠 알려 주면 그 번호의 아이가 있다는 사실이 드러나기 때문이다.
 */
public class ChildNotFoundException extends BusinessException {

    public ChildNotFoundException() {
        super(ErrorCode.CHILD_NOT_FOUND);
    }
}
