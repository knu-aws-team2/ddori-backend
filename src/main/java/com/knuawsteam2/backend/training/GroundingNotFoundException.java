package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class GroundingNotFoundException extends BusinessException {

    public GroundingNotFoundException() {
        super(ErrorCode.GROUNDING_NOT_FOUND);
    }
}
