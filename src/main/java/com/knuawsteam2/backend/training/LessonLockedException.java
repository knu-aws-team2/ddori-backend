package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class LessonLockedException extends BusinessException {

    public LessonLockedException() {
        super(ErrorCode.LESSON_LOCKED);
    }
}
