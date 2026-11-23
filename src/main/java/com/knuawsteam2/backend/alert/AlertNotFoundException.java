package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

/**
 * 없는 알림과 내 지역이 아닌 알림 모두 이 예외로 응답한다.
 * 구분해서 알려 주면 다른 지역의 알림이 있다는 사실이 드러나기 때문이다.
 */
public class AlertNotFoundException extends BusinessException {

    public AlertNotFoundException() {
        super(ErrorCode.ALERT_NOT_FOUND);
    }
}
