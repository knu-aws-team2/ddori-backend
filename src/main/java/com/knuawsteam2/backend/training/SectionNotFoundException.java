package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class SectionNotFoundException extends BusinessException {

    public SectionNotFoundException() {
        super(ErrorCode.SECTION_NOT_FOUND);
    }
}
