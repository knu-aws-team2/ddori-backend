package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class LocationNotAllowedException extends BusinessException {

    public LocationNotAllowedException() {
        super(ErrorCode.LOCATION_NOT_ALLOWED);
    }
}
