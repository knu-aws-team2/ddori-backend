package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

public class VoiceSynthesisFailedException extends BusinessException {

    public VoiceSynthesisFailedException(Throwable cause) {
        super(ErrorCode.VOICE_SYNTHESIS_FAILED, cause);
    }
}
