package com.knuawsteam2.backend.push;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

/** VAPID 키가 설정되지 않아 Web Push를 쓸 수 없을 때 던진다. */
public class PushUnavailableException extends BusinessException {

    public PushUnavailableException() {
        super(ErrorCode.PUSH_UNAVAILABLE);
    }
}
