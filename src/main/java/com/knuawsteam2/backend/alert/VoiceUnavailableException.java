package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;

/** 음성 기능이 꺼져 있을 때(합성기 없음) 던진다. */
public class VoiceUnavailableException extends BusinessException {

    public VoiceUnavailableException() {
        super(ErrorCode.VOICE_UNAVAILABLE);
    }
}
